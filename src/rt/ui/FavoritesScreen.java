package rt.ui;

import javax.microedition.lcdui.Graphics;

import rt.app.ResyTube;
import rt.model.Track;

/** The songs marked by hand. OK plays from the one under the cursor; they can be removed one by one or all at once. */
public final class FavoritesScreen extends ListScreen implements Thumbs.Listener
{
    private final ResyTube app;
    private final Thumbs thumbs = new Thumbs(this, 40, false);
    private boolean confirmClear;

    public FavoritesScreen(ResyTube app)
    {
        super("Favorites");
        this.app = app;
        left = "Back";
        right = "Options";
    }

    protected int count() { return app.favorites.size(); }

    protected int rowHeight() { return TrackRows.HEIGHT; }

    protected void paintRow(Graphics g, int i, int y, boolean focused)
    {
        Track t = app.favorites.at(i);
        boolean playing = app.playback.current() != null && app.playback.current().id.equals(t.id);
        TrackRows.paint(g, t, thumbs.get(t.id), y, focused, width, playing, false);
    }

    protected void paintEmpty(Graphics g, int top, int bottom)
    {
        if (count() > 0) { return; }
        g.setFont(Theme.BODY);
        g.setColor(Theme.MUTED);
        g.drawString("No favorites yet", width / 2, top + 30, Graphics.TOP | Graphics.HCENTER);
        g.setFont(Theme.SMALL);
        g.drawString("Mark songs with the star", width / 2, top + 30 + Theme.BODY.getHeight() + 6, Graphics.TOP | Graphics.HCENTER);
    }

    protected void onSelect(int i)
    {
        app.playback.playList(app.favorites.all(), i);
        app.openNowPlaying();
    }

    protected void onLeft() { thumbs.clearQueue(); app.back(); }

    protected void onRight()
    {
        if (count() == 0) { return; }
        confirmClear = false;
        openMenu(new String[] { "Play from here", "Remove this one", "Remove all" });
    }

    protected void onClear()
    {
        if (count() > 0) { app.favorites.remove(selected); repaint(); }
    }

    protected void onMenu(int item)
    {
        if (confirmClear)
        {
            confirmClear = false;
            if (item == 0) { app.favorites.clear(); }
        }
        else if (item == 0) { onSelect(selected); }
        else if (item == 1) { app.favorites.remove(selected); }
        else
        {
            confirmClear = true;
            openMenu(new String[] { "Yes, remove all", "No" });
            return;
        }
        repaint();
    }

    public void thumbReady() { repaint(); }
}
