package rt.ui;

import java.util.Vector;

import javax.microedition.lcdui.Graphics;

import rt.app.ResyTube;
import rt.model.Page;
import rt.model.Track;

/** Search results: a list of songs that loads its first page, and more on request. */
public final class ResultsScreen extends ListScreen implements Thumbs.Listener
{
    private final ResyTube app;
    private final String query;
    private final Vector tracks = new Vector();
    private final Thumbs thumbs;
    private String next;
    private boolean loading = true;
    private String error = "";
    private int spin;

    public ResultsScreen(ResyTube app, String query)
    {
        super(query);
        this.app = app;
        this.query = query;
        this.thumbs = new Thumbs(this, 40, false);
        left = "Back";
        right = "Options";
        load(null);
    }

    private void load(final String nextPath)
    {
        loading = true;
        error = "";
        repaint();
        new Thread(new Runnable()
        {
            public void run()
            {
                try
                {
                    Page page = nextPath == null ? app.api.search(query) : app.api.more(nextPath);
                    synchronized (tracks)
                    {
                        for (int i = 0; i < page.tracks.size(); i++) { tracks.addElement(page.tracks.elementAt(i)); }
                    }
                    next = page.next;
                    if (tracks.isEmpty()) { error = "No songs found"; }
                }
                catch (Throwable t)
                {
                    String name = t.getClass().getName();
                    name = name.substring(name.lastIndexOf('.') + 1);
                    error = (t.getMessage() == null ? name : name + ": " + t.getMessage());
                }
                loading = false;
                repaint();
            }
        }).start();
        new Thread(new Runnable()
        {
            public void run()
            {
                while (loading)
                {
                    try { Thread.sleep(300); } catch (InterruptedException e) { return; }
                    spin++;
                    repaint();
                }
            }
        }).start();
    }

    protected int count() { return tracks.size(); }

    protected int rowHeight() { return TrackRows.HEIGHT; }

    protected void paintRow(Graphics g, int i, int y, boolean focused)
    {
        Track t = (Track) tracks.elementAt(i);
        boolean playing = app.playback.current() != null && app.playback.current().id.equals(t.id);
        TrackRows.paint(g, t, thumbs.get(t.id), y, focused, width, playing, app.favorites.has(t.id));
    }

    protected void paintEmpty(Graphics g, int top, int bottom)
    {
        String text = null;
        int color = Theme.MUTED;
        if (loading) { text = tracks.isEmpty() ? "Searching" + dots() : null; }
        else if (error.length() > 0 && tracks.isEmpty()) { text = error; color = Theme.ERROR; }
        if (text == null)
        {
            if (loading && !tracks.isEmpty())
            {
                g.setFont(Theme.SMALL);
                g.setColor(Theme.MUTED);
                g.drawString("Loading more" + dots(), width / 2, bottom - Theme.SMALL.getHeight() - 4,
                        Graphics.TOP | Graphics.HCENTER);
            }
            return;
        }
        g.setFont(Theme.SMALL);
        g.setColor(color);
        int y = top + 20;
        int at = 0;
        while (at < text.length() && y < bottom - Theme.SMALL.getHeight())
        {
            int end = text.length();
            while (end > at + 1 && Theme.SMALL.substringWidth(text, at, end - at) > width - 24) { end--; }
            g.drawString(text.substring(at, end), 12, y, Graphics.TOP | Graphics.LEFT);
            y += Theme.SMALL.getHeight() + 2;
            at = end;
        }
    }

    private String dots() { return "...".substring(0, 1 + spin % 3); }

    protected void onSelect(int i)
    {
        // A result plays on its own; the list is not a playlist. Favorites are the playlist.
        app.playOne((Track) tracks.elementAt(i));
    }

    protected void onLeft() { thumbs.clearQueue(); app.back(); }

    protected void onRight()
    {
        if (tracks.isEmpty()) { return; }
        Track t = (Track) tracks.elementAt(selected);
        openMenu(new String[] { "Play", app.favorites.has(t.id) ? "Remove from favorites" : "Add to favorites", "Now playing" });
    }

    protected void onMenu(int item)
    {
        if (selected >= tracks.size()) { return; }
        Track t = (Track) tracks.elementAt(selected);
        if (item == 0) { onSelect(selected); }
        else if (item == 1) { app.favorites.toggle(t); repaint(); }
        else { app.openNowPlaying(); }
    }

    protected void onAction(int action, int keyCode)
    {
        super.onAction(action, keyCode);
        // Reaching the end pulls the next page in, so there is no row to hunt for.
        if (action == DOWN && selected >= tracks.size() - 2 && next != null && !loading) { load(next); }
    }

    public void thumbReady() { repaint(); }
}
