package rt.media;

import java.io.IOException;
import java.io.InputStream;
import java.util.Vector;

import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;
import javax.microedition.media.Manager;
import javax.microedition.media.MediaException;
import javax.microedition.media.Player;
import javax.microedition.media.PlayerListener;
import javax.microedition.media.control.VolumeControl;

import rt.model.Track;
import rt.net.S60Tube;
import rt.store.Prefs;

/**
 * What is playing and what comes next. One Player at a time, created on a
 * worker thread because opening a stream blocks on the network; a generation
 * number makes a slow open for a track nobody wants any more harmless.
 */
public final class Playback implements PlayerListener
{
    public static final int IDLE = 0;
    public static final int LOADING = 1;
    public static final int PLAYING = 2;
    public static final int PAUSED = 3;
    public static final int FAILED = 4;

    public interface Listener { void playbackChanged(); }

    private final S60Tube api;
    private final Prefs prefs;
    private final Vector queue = new Vector();
    private int index = -1;
    private Player player;
    private InputStream stream;
    private HttpConnection connection;
    private boolean filtered;
    private Mp3Filter shaper;
    private String notice = "";
    private long clockStart;
    private long clockHeld = -1;
    private boolean finished;
    private int state = IDLE;
    private String error = "";
    private int generation;
    private Listener listener;

    public Playback(S60Tube api, Prefs prefs)
    {
        this.api = api;
        this.prefs = prefs;
    }

    public void setListener(Listener value) { listener = value; }

    public synchronized int state() { return state; }
    public synchronized String error() { return error; }
    /** A short remark about how this song is being played, or empty. */
    public synchronized String notice() { return notice; }
    public synchronized boolean filtered() { return filtered; }
    /** Kilobytes of the song the speaker filter has read, 0 when it is not in use. */
    public long shapedKb() { Mp3Filter f = shaper; return f == null ? 0 : f.consumed / 1024; }
    /** True when the last song played to its end. */
    public synchronized boolean finished() { return finished; }
    public synchronized int size() { return queue.size(); }
    public synchronized int index() { return index; }

    public synchronized Track current()
    {
        return index >= 0 && index < queue.size() ? (Track) queue.elementAt(index) : null;
    }

    public synchronized Track at(int i) { return (Track) queue.elementAt(i); }

    /** Replace the queue with these tracks and start at one of them. */
    public void playList(Vector tracks, int start)
    {
        synchronized (this)
        {
            queue.removeAllElements();
            for (int i = 0; i < tracks.size(); i++) { queue.addElement(tracks.elementAt(i)); }
        }
        playIndex(start);
    }

    public void playIndex(int i)
    {
        final int gen;
        final Track track;
        synchronized (this)
        {
            if (i < 0 || i >= queue.size()) { return; }
            index = i;
            track = (Track) queue.elementAt(i);
            gen = ++generation;
            release();
            if (track.seconds() > MAX_SECONDS)
            {
                state = FAILED;
                error = "Too long (over " + (MAX_SECONDS / 60) + " min): the phone could run out of memory";
                finished = false;
                changed();
                return;
            }
            state = LOADING;
            finished = false;
            error = "";
        }
        changed();
        new Thread(new Runnable()
        {
            public void run() { open(track, gen); }
        }).start();
    }

    /** The phone's player may hold a whole stream in memory; a long concert could take the phone down. */
    private static final int MAX_SECONDS = 30 * 60;
    private static final int WAY_SPEAKER = 0;
    private static final int WAY_URL = 1;
    private static final int WAY_STREAM = 2;

    /**
     * Tries the ways of playing a song in turn: the reshaped stream (speaker sound), the phone's own
     * player on the address, and our own HTTP stream. No prefetch: on S60 it can fail where start()
     * works, and start() does the same work.
     */
    private static final long WAY_TIMEOUT = 60000L;
    private int attemptSeq;

    private static final class Outcome
    {
        boolean done;
        String error;     // null: playing
        // What the attempt has opened, so that a try given up on can be closed by whoever gave up.
        volatile Player p;
        volatile InputStream in;
        volatile HttpConnection hc;
    }

    private void open(Track track, int gen)
    {
        String last = "";
        int first = prefs.sound == Prefs.SOUND_SPEAKER ? WAY_SPEAKER : WAY_URL;
        for (int way = first; way <= WAY_STREAM; way++)
        {
            final Track tr = track;
            final int g = gen;
            final int w = way;
            final Outcome out = new Outcome();
            final int id;
            synchronized (this) { if (gen != generation) { return; } id = ++attemptSeq; }
            new Thread(new Runnable()
            {
                public void run()
                {
                    String e = attempt(tr, g, id, w, out);
                    synchronized (out) { out.error = e; out.done = true; out.notifyAll(); }
                }
            }).start();
            long until = System.currentTimeMillis() + WAY_TIMEOUT;
            synchronized (out)
            {
                while (!out.done)
                {
                    long left = until - System.currentTimeMillis();
                    if (left <= 0) { break; }
                    try { out.wait(left); } catch (InterruptedException e) { return; }
                }
            }
            String name = way == WAY_SPEAKER ? "speaker" : way == WAY_URL ? "direct" : "stream";
            if (out.done && out.error == null) { return; }
            synchronized (this)
            {
                if (gen != generation) { return; }
                if (!out.done) { attemptSeq++; release(); }   // a late finish of this try must close itself
            }
            if (!out.done)
            {
                closePlayer(out.p, this);
                closeQuietly(out.in, out.hc);
            }
            last = last + (last.length() > 0 ? "; " : "") + name + ": " + (out.done ? out.error : "no answer in " + (WAY_TIMEOUT / 1000) + " s");
        }
        synchronized (this)
        {
            if (gen != generation) { return; }
            state = FAILED;
            error = "Cannot play - " + last;
        }
        changed();
    }

    /** One way of playing the song; null when it is playing, else why not. */
    private String attempt(Track track, int gen, int id, int way, Outcome out)
    {
        Player p = null;
        InputStream in = null;
        HttpConnection hc = null;
        Mp3Filter shape = null;
        try
        {
            if (way == WAY_URL && !Track.isSample(track.id))
            {
                p = Manager.createPlayer(api.playUrl(track));
            }
            else
            {
                InputStream raw;
                if (Track.isSample(track.id))
                {
                    raw = getClass().getResourceAsStream("/selftest.mp3");
                    if (raw == null) { throw new IOException("no sample"); }
                }
                else
                {
                    hc = (HttpConnection) Connector.open(api.streamUrl(track));
                    out.hc = hc;
                    hc.setRequestProperty("User-Agent", rt.net.Http.USER_AGENT);
                    raw = hc.openInputStream();
                }
                if (way == WAY_SPEAKER)
                {
                    shape = new Mp3Filter(raw, Mp3Voicing.speaker());
                    in = shape;
                }
                else { in = raw; }
                out.in = in;
                p = Manager.createPlayer(in, "audio/mpeg");
            }
            out.p = p;
            p.addPlayerListener(this);
            try { p.realize(); } catch (Throwable ignored) { }
            applyVolume(p);
            synchronized (this)
            {
                if (gen != generation || id != attemptSeq) { closePlayer(p, this); closeQuietly(in, hc); return "abandoned"; }
                player = p;
                stream = in;
                connection = hc;
                shaper = shape;
                filtered = shape != null;
            }
            p.start();
            synchronized (this)
            {
                if (gen != generation || id != attemptSeq) { return "abandoned"; }
                state = PLAYING;
                clockStart = System.currentTimeMillis();
                clockHeld = -1;
            }
            changed();
            return null;
        }
        catch (Throwable t)
        {
            synchronized (this)
            {
                if (player == p && p != null) { release(); }
            }
            closePlayer(p, this);
            closeQuietly(in, hc);
            return describe(t);
        }
    }

    private static void closeQuietly(InputStream in, HttpConnection hc)
    {
        if (in != null) { try { in.close(); } catch (Throwable ignored) { } }
        if (hc != null) { try { hc.close(); } catch (Throwable ignored) { } }
    }

    private static String describe(Throwable t)
    {
        String m = t.getMessage();
        if (t instanceof MediaException) { return m == null ? "the phone could not play this" : m; }
        if (t instanceof IOException) { return m == null ? "network error" : m; }
        return t.getClass().getName() + (m == null ? "" : ": " + m);
    }

    public void toggle()
    {
        Player p;
        synchronized (this) { p = player; }
        if (p == null) { return; }
        try
        {
            if (state() == PLAYING)
            {
                p.stop();
                synchronized (this) { state = PAUSED; clockHeld = System.currentTimeMillis() - clockStart; }
            }
            else if (state() == PAUSED)
            {
                p.start();
                synchronized (this) { state = PLAYING; clockStart = System.currentTimeMillis() - Math.max(0, clockHeld); clockHeld = -1; }
            }
        }
        catch (Throwable t) { synchronized (this) { state = FAILED; error = describe(t); } }
        changed();
    }

    public void next(boolean wrap)
    {
        int n;
        synchronized (this) { n = index + 1; if (n >= queue.size()) { n = wrap && queue.size() > 0 ? 0 : -1; } }
        if (n >= 0) { playIndex(n); }
        else { stop(); }
    }

    public void previous()
    {
        long pos = position();
        int i;
        synchronized (this) { i = index; }
        // A restart if the song is already well under way, as on any player.
        if (pos > 3000 || i <= 0) { seek(0); }
        else { playIndex(i - 1); }
    }

    public void stop()
    {
        synchronized (this) { generation++; release(); state = IDLE; }
        changed();
    }

    /** Milliseconds played, 0 when nothing is open. */
    public long position()
    {
        Player p;
        boolean own;
        long held;
        long start;
        synchronized (this) { p = player; own = filtered; held = clockHeld; start = clockStart; }
        if (p == null) { return 0; }
        if (!own)
        {
            try
            {
                long t = p.getMediaTime();
                if (t >= 0) { return t / 1000L; }
            }
            catch (Throwable ignored) { }
        }
        // A stream we feed ourselves has no clock of its own on some phones.
        if (held >= 0) { return held; }
        return Math.max(0, System.currentTimeMillis() - start);
    }

    public void seek(long ms)
    {
        Player p;
        boolean own;
        synchronized (this) { p = player; own = filtered; }
        if (p == null) { return; }
        if (own)   // a reshaped stream cannot be jumped into, only restarted
        {
            if (ms <= 0) { playIndex(index()); }
            return;
        }
        try { p.setMediaTime(Math.max(0, ms) * 1000L); }
        catch (Throwable ignored) { }
    }

    public void setVolume(int percent)
    {
        prefs.volume = Math.max(0, Math.min(100, percent));
        Player p;
        synchronized (this) { p = player; }
        if (p != null) { applyVolume(p); }
        changed();
    }

    private void applyVolume(Player p)
    {
        try
        {
            VolumeControl v = (VolumeControl) p.getControl("VolumeControl");
            if (v != null) { v.setLevel(prefs.volume); }
        }
        catch (Throwable ignored) { }
    }

    /** Stop, deallocate, close: S60 keeps the decoder and its buffer until all three are done. */
    private static void closePlayer(Player p, PlayerListener l)
    {
        if (p == null) { return; }
        try { if (l != null) { p.removePlayerListener(l); } } catch (Throwable ignored) { }
        try { p.stop(); } catch (Throwable ignored) { }
        try { p.deallocate(); } catch (Throwable ignored) { }
        try { p.close(); } catch (Throwable ignored) { }
    }

    private void release()
    {
        Player p = player;
        InputStream in = stream;
        HttpConnection hc = connection;
        player = null;
        stream = null;
        connection = null;
        filtered = false;
        shaper = null;
        notice = "";
        if (p != null)
        {
            closePlayer(p, this);
        }
        closeQuietly(in, hc);
    }

    public void playerUpdate(Player p, String event, Object data)
    {
        if (PlayerListener.END_OF_MEDIA.equals(event))
        {
            boolean mine;
            synchronized (this) { mine = p == player; }
            if (!mine) { return; }
            long played;
            synchronized (this) { played = System.currentTimeMillis() - clockStart; }
            if (played < 3000 && !Track.isSample(((Track) queue.elementAt(index)).id))
            {
                // A stream that ends the moment it starts is broken; moving on would loop on it forever.
                synchronized (this) { state = FAILED; error = "The stream ended right after starting"; }
                changed();
                return;
            }
            synchronized (this) { finished = true; }
            next(prefs.repeat);
        }
        else if (PlayerListener.ERROR.equals(event))
        {
            synchronized (this)
            {
                if (p != player) { return; }
                state = FAILED;
                error = String.valueOf(data);
            }
            changed();
        }
    }

    private void changed()
    {
        Listener l = listener;
        if (l != null) { l.playbackChanged(); }
    }
}
