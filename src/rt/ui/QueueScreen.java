package rt.ui;

import javax.microedition.lcdui.Graphics;

import rt.app.ResyTube;
import rt.model.Track;

/** What is lined up to play, with the current song marked. */
public final class QueueScreen extends ListScreen implements Thumbs.Listener
{
    private final ResyTube app;
    private final Thumbs thumbs = new Thumbs(this, 40, false);

    public QueueScreen(ResyTube app)
    {
        super("Queue");
        this.app = app;
        left = "Back";
        right = "Play";
        selected = Math.max(0, app.playback.index());
    }

    protected int count() { return app.playback.size(); }

    protected int rowHeight() { return TrackRows.HEIGHT; }

    protected void paintRow(Graphics g, int i, int y, boolean focused)
    {
        Track t = app.playback.at(i);
        TrackRows.paint(g, t, thumbs.get(t.id), y, focused, width, i == app.playback.index());
    }

    protected void paintEmpty(Graphics g, int top, int bottom)
    {
        if (count() > 0) { return; }
        g.setFont(Theme.BODY);
        g.setColor(Theme.MUTED);
        g.drawString("The queue is empty", width / 2, top + 30, Graphics.TOP | Graphics.HCENTER);
    }

    protected void onSelect(int i)
    {
        app.playback.playIndex(i);
        app.back();
        app.openNowPlaying();
    }

    protected void onLeft() { app.back(); }

    protected void onRight() { if (count() > 0) { onSelect(selected); } }

    public void thumbReady() { repaint(); }
}
