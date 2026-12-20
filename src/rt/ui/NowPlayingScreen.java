package rt.ui;

import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

import rt.app.ResyTube;
import rt.media.Playback;
import rt.model.Track;
import rt.store.Prefs;

/**
 * The player. OK is play / pause (and play again once a song is over); the big button shows what OK will do.
 * The d-pad only moves between the progress bar and the buttons; OK presses the one it is on. Left / Right
 * seek 10 seconds only while the progress bar is selected, and change the volume on the volume bar (the
 * phone's side keys do it too). 0 marks a favorite.
 */
public final class NowPlayingScreen extends Screen implements Playback.Listener, Thumbs.Listener
{
    private final ResyTube app;
    private Thumbs covers;
    private boolean shown;
    private int tick;   // a new repaint thread replaces the old one; the old one sees its number is stale and ends
    private long volumeShownAt;
    // What the d-pad is on: the progress bar (left/right seek) or one of the buttons.
    private static final int BAR = 0, VOL = 5, PREV = 1, PLAY = 2, NEXT = 3, STAR = 4;
    private int focus = PLAY;
    private int unknownKey;   // shown for a moment so the phone's volume key codes can be learnt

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
        final int mine = ++tick;
        app.playback.setListener(this);
        new Thread(new Runnable()
        {
            public void run()
            {
                while (shown && mine == tick)
                {
                    try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
                    repaint();
                }
            }
        }).start();
    }

    protected void hideNotify() { shown = false; }

    private boolean hasList() { return app.playback.size() > 1; }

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
        int state = pb.state();
        int btn = Math.min(46, (bottom - top) / 6);
        int controlsY = bottom - btn - 8;
        int y = top + 8;

        // Cover (as large as the room allows), or the reason nothing plays.
        int textH = Theme.TITLE.getHeight() * 2 + Theme.SMALL.getHeight() * 2 + 40;   // title, channel, bar, times
        int avail = controlsY - top - 36 - textH;
        int coverH = Math.min((width - 24) * 9 / 16, avail);
        int coverW = coverH * 16 / 9;
        if (state == Playback.FAILED)
        {
            g.setFont(Theme.SMALL);
            g.setColor(Theme.ERROR);
            int lines = Math.max(3, Math.min(8, (controlsY - top - 20 - textH) / Theme.SMALL.getHeight()));
            wrapped(g, pb.error(), Theme.SMALL, 12, y, width - 24, lines);
            y += lines * Theme.SMALL.getHeight() + 6;
        }
        else if (coverH >= 50 && app.prefs.covers)
        {
            if (covers == null) { covers = new Thumbs(this, coverW, true); }
            Image pic = covers.get(t.id);
            int cx0 = (width - coverW) / 2;
            g.setColor(Theme.SURFACE);
            g.fillRect(cx0, y, coverW, coverH);
            if (pic != null) { g.drawImage(pic, cx0, y, Graphics.TOP | Graphics.LEFT); }
            y += coverH + 10;
        }
        g.setFont(Theme.TITLE);
        g.setColor(Theme.TEXT);
        y = wrapped(g, t.title, Theme.TITLE, 12, y, width - 24, 2);
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        g.drawString(Theme.fit(t.channel, Theme.SMALL, width - 24), 12, y + 2, Graphics.TOP | Graphics.LEFT);
        y += Theme.SMALL.getHeight() + 10;

        // Progress.
        long pos = pb.position();
        long total = t.seconds() * 1000L;
        int barW = width - 24;
        if (focus == BAR)
        {
            g.setColor(Theme.ACCENT);
            g.drawRect(8, y - 5, barW + 7, 13);
        }
        g.setColor(Theme.LINE);
        g.fillRect(12, y, barW, 3);
        if (total > 0 && state != Playback.LOADING)
        {
            g.setColor(Theme.ACCENT);
            g.fillRect(12, y, (int) Math.min(barW, barW * pos / total), 3);
        }
        y += 7;
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        g.drawString(state == Playback.LOADING ? "0:00" : Theme.clock(pos), 12, y, Graphics.TOP | Graphics.LEFT);
        g.drawString(t.duration, width - 12, y, Graphics.TOP | Graphics.RIGHT);
        String status = "";
        if (state == Playback.LOADING) { status = pb.shapedKb() > 0 ? "Loading " + pb.shapedKb() + " kB" : "Loading..."; }
        else if (state == Playback.PAUSED) { status = "Paused"; }
        else if (state == Playback.PLAYING && pb.filtered()) { status = "Speaker sound"; }
        else if (state != Playback.PLAYING && pb.finished()) { status = "Finished"; }
        g.drawString(status, width / 2, y, Graphics.TOP | Graphics.HCENTER);

        // Controls: previous, play/pause, next; the star on the right.
        int cy = controlsY;
        int cx = width / 2;
        int small = btn * 2 / 3;
        boolean active = state == Playback.PLAYING || state == Playback.LOADING;
        g.setColor(Theme.ACCENT);
        g.fillArc(cx - btn / 2, cy, btn, btn, 0, 360);
        g.setColor(Theme.ON_ACCENT);
        int icon = btn / 2;
        if (active) { Icons.pause(g, cx - icon / 2, cy + (btn - icon) / 2, icon); }
        else { Icons.play(g, cx - icon / 2 + 1, cy + (btn - icon) / 2, icon); }
        g.setColor(Theme.TEXT);
        if (focus == PLAY) { g.drawArc(cx - btn / 2 - 3, cy - 3, btn + 6, btn + 6, 0, 360); }
        if (focus == PREV) { g.drawRect(cx - btn / 2 - 16 - small - 4, cy + (btn - small) / 2 - 4, small + 8, small + 8); }
        if (focus == NEXT) { g.drawRect(cx + btn / 2 + 12, cy + (btn - small) / 2 - 4, small + 8, small + 8); }
        if (focus == STAR) { g.drawRect(width - 26 - 14, cy + btn / 2 - 14, 28, 28); }
        g.setColor(hasList() ? Theme.TEXT : Theme.LINE);
        Icons.previous(g, cx - btn / 2 - 16 - small, cy + (btn - small) / 2, small);
        Icons.next(g, cx + btn / 2 + 16, cy + (btn - small) / 2, small);
        g.setColor(app.favorites.has(t.id) ? Theme.ACCENT : Theme.MUTED);
        Icons.star(g, width - 26, cy + btn / 2, 10, app.favorites.has(t.id));

        // Volume: always visible, a speaker icon and a bar just above the buttons.
        int vy = controlsY - 18;
        int vx = 34;
        int vw = width - vx - 44;
        int level = app.prefs.volume;
        if (focus == VOL)
        {
            g.setColor(Theme.ACCENT);
            g.drawRect(8, vy - 7, width - 16, 18);
        }
        g.setColor(Theme.MUTED);
        g.fillRect(14, vy - 2, 4, 8);
        g.fillTriangle(18, vy + 2, 24, vy - 4, 24, vy + 8);
        if (level > 0) { g.drawArc(22, vy - 3, 8, 10, -50, 100); }
        g.setColor(Theme.LINE);
        g.fillRect(vx, vy, vw, 4);
        g.setColor(Theme.TEXT);
        g.fillRect(vx, vy, vw * level / 100, 4);
        g.setFont(Theme.SMALL);
        g.drawString(String.valueOf(level), width - 12, vy - Theme.SMALL.getHeight() / 2 + 2, Graphics.TOP | Graphics.RIGHT);
        if (unknownKey != 0 && System.currentTimeMillis() - volumeShownAt < 2000)
        {
            g.drawString("key " + unknownKey, width - 12, vy - Theme.SMALL.getHeight() - 8, Graphics.TOP | Graphics.RIGHT);
        }
    }

    private static int wrapped(Graphics g, String text, Font f, int x, int y, int w, int lines)
    {
        int start = 0;
        for (int line = 0; line < lines && start < text.length(); line++)
        {
            int end = text.length();
            while (end > start + 1 && f.substringWidth(text, start, end - start) > w) { end--; }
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

    private void playPause()
    {
        Playback pb = app.playback;
        int state = pb.state();
        if (state == Playback.PLAYING || state == Playback.PAUSED) { pb.toggle(); }
        else if (state != Playback.LOADING) { pb.playIndex(Math.max(0, pb.index())); }   // play again after the end or a failure
    }

    private void press()
    {
        Playback pb = app.playback;
        Track t = pb.current();
        if (focus == PREV) { if (hasList()) { pb.previous(); } }
        else if (focus == NEXT) { if (hasList()) { pb.next(app.prefs.repeat); } }
        else if (focus == STAR) { if (t != null) { app.favorites.toggle(t); } }
        else { playPause(); }
    }

    protected void onAction(int action, int keyCode)
    {
        Playback pb = app.playback;
        if (action == FIRE) { press(); }
        else if (action == UP) { focus = focus == BAR ? BAR : focus == VOL ? BAR : VOL; }
        else if (action == DOWN) { focus = focus == BAR ? VOL : PLAY; }
        else if (focus == VOL) { volume(action == LEFT ? -10 : 10); }
        else if (focus == BAR)
        {
            pb.seek(pb.position() + (action == LEFT ? -10000 : 10000));
        }
        else if (action == LEFT) { focus = focus == PLAY ? PREV : focus == NEXT ? PLAY : focus == STAR ? NEXT : PREV; }
        else if (action == RIGHT) { focus = focus == PREV ? PLAY : focus == PLAY ? NEXT : STAR; }
        repaint();
    }

    /** Side volume keys, for phones that hand them to the program (codes vary by model). */
    protected void onOther(int keyCode)
    {
        if (keyCode == -36 || keyCode == -13 || keyCode == 0x1000 + 1) { volume(10); }
        else if (keyCode == -37 || keyCode == -14 || keyCode == 0x1000 + 2) { volume(-10); }
        else { unknownKey = keyCode; volumeShownAt = System.currentTimeMillis(); }
        repaint();
    }

    protected void onDigit(int digit)
    {
        if (digit == 5) { playPause(); }
        else if (digit == 0 && app.playback.current() != null) { app.favorites.toggle(app.playback.current()); }
        repaint();
    }

    private void volume(int delta)
    {
        app.playback.setVolume(app.prefs.volume + delta);
        volumeShownAt = System.currentTimeMillis();
    }

    protected void onLeft() { app.back(); }

    protected void onRight()
    {
        Track t = app.playback.current();
        openMenu(new String[] {
            t != null && app.favorites.has(t.id) ? "Remove from favorites" : "Add to favorites",
            app.prefs.sound == Prefs.SOUND_SPEAKER ? "Sound: Speaker" : "Sound: Original",
            app.prefs.repeat ? "Repeat list: On" : "Repeat list: Off",
            "Favorites",
            "Stop" });
    }

    protected void onMenu(int item)
    {
        Track t = app.playback.current();
        if (item == 0 && t != null) { app.favorites.toggle(t); }
        else if (item == 1)
        {
            app.prefs.sound = app.prefs.sound == Prefs.SOUND_SPEAKER ? Prefs.SOUND_ORIGINAL : Prefs.SOUND_SPEAKER;
            app.prefs.save();
            if (t != null && app.playback.state() != Playback.IDLE) { app.playback.playIndex(app.playback.index()); }
        }
        else if (item == 2) { app.prefs.repeat = !app.prefs.repeat; app.prefs.save(); }
        else if (item == 3) { app.openFavorites(); }
        else if (item == 4) { app.playback.stop(); app.back(); }
        repaint();
    }

    public void playbackChanged() { repaint(); }

    public void thumbReady() { repaint(); }
}
