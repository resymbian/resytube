package rt.ui;

import javax.microedition.lcdui.Graphics;

import rt.app.ResyTube;
import rt.media.Playback;

/** Start page: search, recent searches, and the way to the player, queue and settings. */
public final class HomeScreen extends ListScreen implements Playback.Listener
{
    private static final int SEARCH = 0;
    private static final int RECENT = 1;
    private static final int PLAYING = 2;
    private static final int FAVORITES = 3;
    private static final int SETTINGS = 4;
    private static final int SAMPLE = 5;

    private final ResyTube app;
    private int[] kind = new int[0];
    private String[] label = new String[0];

    public HomeScreen(ResyTube app)
    {
        super("ResyTube");
        this.app = app;
        left = "Exit";
        right = "Search";
        app.playback.setListener(this);
        rebuild();
    }

    private void rebuild()
    {
        int recent = app.prefs.recent.size();
        boolean playing = app.playback.current() != null && app.playback.state() != rt.media.Playback.IDLE;
        boolean sample = getClass().getResourceAsStream("/selftest.mp3") != null;
        int n = 1 + recent + (playing ? 1 : 0) + 2 + (sample ? 1 : 0);
        kind = new int[n];
        label = new String[n];
        int k = 0;
        kind[k] = SEARCH; label[k++] = "Search music";
        if (playing) { kind[k] = PLAYING; label[k++] = "Now playing"; }
        kind[k] = FAVORITES; label[k++] = "Favorites";
        for (int i = 0; i < recent; i++) { kind[k] = RECENT; label[k++] = (String) app.prefs.recent.elementAt(i); }
        kind[k] = SETTINGS; label[k++] = "Settings";
        if (sample) { kind[k] = SAMPLE; label[k++] = "Test song"; }
    }

    protected int count() { return kind.length; }

    protected int rowHeight() { return Theme.BODY.getHeight() + 14; }

    protected void paintRow(Graphics g, int i, int y, boolean focused)
    {
        g.setFont(Theme.BODY);
        int x = 14;
        if (kind[i] == RECENT)
        {
            g.setColor(Theme.MUTED);
            g.drawArc(x, y + rowHeight() / 2 - 4, 8, 8, 0, 360);
            x += 18;
        }
        g.setColor(kind[i] == SEARCH ? Theme.ACCENT : (focused ? Theme.TEXT : Theme.TEXT));
        String text = label[i];
        if (kind[i] == PLAYING && app.playback.current() != null) { text = "Now playing: " + app.playback.current().title; }
        if (kind[i] == FAVORITES) { text = "Favorites  (" + app.favorites.size() + ")"; }
        g.drawString(Theme.fit(text, Theme.BODY, width - x - 12), x, y + 7, Graphics.TOP | Graphics.LEFT);
    }

    protected void onSelect(int i)
    {
        switch (kind[i])
        {
            case SEARCH: search(); break;
            case RECENT: app.openSearch(label[i]); break;
            case PLAYING: app.openNowPlaying(); break;
            case FAVORITES: app.openFavorites(); break;
            case SAMPLE: app.playSample(); break;
            default: app.openSettings(); break;
        }
    }

    private void search()
    {
        app.askText("Search music", "", 64, new ResyTube.TextResult()
        {
            public void entered(String text) { app.openSearch(text); }
        });
    }

    protected void onLeft() { app.exit(); }

    protected void onRight() { search(); }

    public void playbackChanged()
    {
        rebuild();
        repaint();
    }

    protected void showNotify() { rebuild(); }
}
