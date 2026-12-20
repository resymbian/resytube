package rt.ui;

import java.util.Vector;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

import rt.model.Track;

/** The row used wherever a list of songs is shown: cover, title, who and how long. */
final class TrackRows
{
    static final int HEIGHT = 52;
    private static final int PIC = 40;

    private TrackRows() { }

    static void paint(Graphics g, Track t, Image pic, int y, boolean focused, int width, boolean playing, boolean favourite)
    {
        int picX = 12;
        int picY = y + (HEIGHT - PIC) / 2;
        if (pic != null) { g.drawImage(pic, picX, picY, Graphics.TOP | Graphics.LEFT); }
        else
        {
            g.setColor(Theme.LINE);
            g.fillRect(picX, picY, PIC, PIC);
        }
        int tx = picX + PIC + 10;
        int tw = width - tx - (favourite ? 26 : 10);
        if (favourite)
        {
            g.setColor(Theme.ACCENT);
            Icons.star(g, width - 18, y + HEIGHT / 2, 7, true);
        }
        g.setFont(Theme.BODY);
        g.setColor(playing ? Theme.ACCENT : Theme.TEXT);
        g.drawString(Theme.fit(t.title, Theme.BODY, tw), tx, y + 6, Graphics.TOP | Graphics.LEFT);
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        String sub = t.channel;
        if (t.duration.length() > 0) { sub = sub.length() == 0 ? t.duration : sub + "  " + t.duration; }
        g.drawString(Theme.fit(sub, Theme.SMALL, tw), tx, y + 6 + Theme.BODY.getHeight() + 2, Graphics.TOP | Graphics.LEFT);
    }

    static Vector copy(Vector v)
    {
        Vector out = new Vector(v.size());
        for (int i = 0; i < v.size(); i++) { out.addElement(v.elementAt(i)); }
        return out;
    }
}
