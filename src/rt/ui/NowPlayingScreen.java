package rt.ui;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

import rt.app.ResyTube;
import rt.media.Playback;
import rt.model.Track;
import rt.store.Prefs;

/** The player: cover, title, progress and the few keys that matter. */
public final class NowPlayingScreen extends Screen implements Playback.Listener, Thumbs.Listener
{
    private final ResyTube app;
    private Thumbs covers;
    private boolean shown;
    private long volumeShownAt;

    public NowPlayingScreen(ResyTube app)
    {
        super("Now playing");
        this.app = app;
        left = "Back";
        right = "Menu";
    }

    protected void showNotify()
    {
        shown = true;
        app.playback.setListener(this);
        new Thread(new Runnable()
        {
            public void run()
            {
                while (shown)
                {
                    try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
                    repaint();
                }
            }
        }).start();
    }

    protected void hideNotify() { shown = false; }

    protected void paintBody(Graphics g, int top, int bottom)
    {
        Playback pb = app.playback;
        Track t = pb.current();
        if (t == null)
        {
            g.setFont(Theme.BODY);
            g.setColor(Theme.MUTED);
            g.drawString("Nothing playing", width / 2, top + 30, Graphics.TOP | Graphics.HCENTER);
            return;
        }
        int y = top + 8;
        int coverW = width - 24;
        int coverH = coverW * 9 / 16;
        // A short screen gives the cover up before it squeezes the controls.
        boolean cover = app.prefs.covers && bottom - top > 250;
        if (cover)
        {
            if (covers == null) { covers = new Thumbs(this, coverW, true); }
            Image pic = covers.get(t.id);
            g.setColor(Theme.SURFACE);
            g.fillRect(12, y, coverW, coverH);
            if (pic != null) { g.drawImage(pic, 12, y, Graphics.TOP | Graphics.LEFT); }
            y += coverH + 10;
        }
        g.setFont(Theme.TITLE);
        g.setColor(Theme.TEXT);
        y = wrapped(g, t.title, Theme.TITLE, 12, y, width - 24, 2);
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        g.drawString(Theme.fit(t.channel, Theme.SMALL, width - 24), 12, y + 2, Graphics.TOP | Graphics.LEFT);
        y += Theme.SMALL.getHeight() + 12;

        long pos = pb.position();
        long total = t.seconds() * 1000L;
        int barW = width - 24;
        g.setColor(Theme.LINE);
        g.fillRect(12, y, barW, 3);
        if (total > 0)
        {
            g.setColor(Theme.ACCENT);
            g.fillRect(12, y, (int) Math.min(barW, barW * pos / total), 3);
        }
        y += 8;
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        g.drawString(Theme.clock(pos), 12, y, Graphics.TOP | Graphics.LEFT);
        g.drawString(t.duration, width - 12, y, Graphics.TOP | Graphics.RIGHT);

        String status;
        int color = Theme.MUTED;
        switch (pb.state())
        {
            case Playback.LOADING: status = pb.shapedKb() > 0 ? "Loading... " + pb.shapedKb() + " kB" : "Loading..."; break;
            case Playback.PLAYING: status = pb.filtered() ? "Playing - speaker sound (" + pb.shapedKb() + " kB)" : "Playing"; break;
            case Playback.PAUSED: status = "Paused"; break;
            case Playback.FAILED: status = pb.error(); color = Theme.ERROR; break;
            default: status = pb.finished() ? "Finished" : ""; break;
        }
        String remark = pb.state() == Playback.FAILED ? "" : pb.notice();
        if (pb.state() == Playback.FAILED)
        {
            g.setFont(Theme.SMALL);
            g.setColor(Theme.ERROR);
            wrapped(g, status, Theme.SMALL, 12, bottom - Theme.SMALL.getHeight() * 4 - 4, width - 24, 4);
            status = "";
        }
        else if (remark.length() > 0)
        {
            g.setFont(Theme.SMALL);
            g.setColor(Theme.ERROR);
            wrapped(g, remark, Theme.SMALL, 12, bottom - Theme.SMALL.getHeight() * 3 - Theme.BODY.getHeight() - 8, width - 24, 3);
        }
        y = bottom - Theme.BODY.getHeight() - 8;
        g.setFont(Theme.BODY);
        g.setColor(color);
        g.drawString(Theme.fit(status, Theme.BODY, width - 24), width / 2, y, Graphics.TOP | Graphics.HCENTER);

        if (System.currentTimeMillis() - volumeShownAt < 1500)
        {
            int vw = width - 24;
            int vy = y - 10;
            g.setColor(Theme.LINE);
            g.fillRect(12, vy, vw, 4);
            g.setColor(Theme.TEXT);
            g.fillRect(12, vy, vw * app.prefs.volume / 100, 4);
        }
    }

    private static int wrapped(Graphics g, String text, javax.microedition.lcdui.Font f, int x, int y, int w, int lines)
    {
        int start = 0;
        for (int line = 0; line < lines && start < text.length(); line++)
        {
            int end = text.length();
            while (end > start + 1 && f.substringWidth(text, start, end - start) > w)
            {
                end--;
            }
            if (end < text.length())
            {
                int space = text.lastIndexOf(' ', end);
                if (space > start) { end = space; }
            }
            String piece = text.substring(start, end).trim();
            if (line == lines - 1 && end < text.length()) { piece = Theme.fit(text.substring(start).trim(), f, w); end = text.length(); }
            g.drawString(piece, x, y, Graphics.TOP | Graphics.LEFT);
            y += f.getHeight();
            start = end;
        }
        return y;
    }

    protected void onAction(int action, int keyCode)
    {
        if (action == FIRE) { app.playback.toggle(); }
        else if (action == LEFT) { app.playback.previous(); }
        else if (action == RIGHT) { app.playback.next(app.prefs.repeat); }
        else if (action == UP) { volume(10); }
        else if (action == DOWN) { volume(-10); }
        repaint();
    }

    protected void onDigit(int digit)
    {
        if (digit == 5) { app.playback.toggle(); repaint(); }
    }

    private void volume(int delta)
    {
        app.playback.setVolume(app.prefs.volume + delta);
        volumeShownAt = System.currentTimeMillis();
    }

    protected void onLeft() { app.back(); }

    protected void onRight()
    {
        openMenu(new String[] {
            app.prefs.sound == Prefs.SOUND_SPEAKER ? "Sound: Speaker" : "Sound: Original",
            app.prefs.repeat ? "Repeat: On" : "Repeat: Off",
            "Queue",
            "Stop" });
    }

    protected void onMenu(int item)
    {
        if (item == 0)
        {
            app.prefs.sound = app.prefs.sound == Prefs.SOUND_SPEAKER ? Prefs.SOUND_ORIGINAL : Prefs.SOUND_SPEAKER;
            app.prefs.save();
        }
        else if (item == 1) { app.prefs.repeat = !app.prefs.repeat; app.prefs.save(); }
        else if (item == 2) { app.openQueue(); }
        else { app.playback.stop(); app.back(); }
        repaint();
    }

    public void playbackChanged() { repaint(); }

    public void thumbReady() { repaint(); }
}
