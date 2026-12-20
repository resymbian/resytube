package rt.ui;

import javax.microedition.lcdui.Graphics;

/** Small icons drawn with shapes, so they scale and need no picture files. */
public final class Icons
{
    private Icons() { }

    /** Play triangle inside a box of {@code s} pixels at (x, y). */
    public static void play(Graphics g, int x, int y, int s)
    {
        g.fillTriangle(x + s / 5, y, x + s / 5, y + s, x + s, y + s / 2);
    }

    public static void pause(Graphics g, int x, int y, int s)
    {
        int bar = Math.max(2, s / 3);
        g.fillRect(x + s / 6, y, bar, s);
        g.fillRect(x + s - s / 6 - bar, y, bar, s);
    }

    public static void next(Graphics g, int x, int y, int s)
    {
        g.fillTriangle(x, y, x, y + s, x + s * 2 / 3, y + s / 2);
        g.fillRect(x + s * 3 / 4, y, Math.max(2, s / 5), s);
    }

    public static void previous(Graphics g, int x, int y, int s)
    {
        g.fillTriangle(x + s, y, x + s, y + s, x + s / 3, y + s / 2);
        g.fillRect(x, y, Math.max(2, s / 5), s);
    }

    /** Five-point star; filled when {@code on}, outline otherwise. */
    public static void star(Graphics g, int cx, int cy, int r, boolean on)
    {
        int[] px = new int[10];
        int[] py = new int[10];
        int[] cos = { 0, 588, 951, 951, 588, 0, -588, -951, -951, -588 };
        int[] sin = { -1000, -809, -309, 309, 809, 1000, 809, 309, -309, -809 };
        for (int k = 0; k < 10; k++)
        {
            int rad = k % 2 == 0 ? r : r * 2 / 5;
            px[k] = cx + cos[k] * rad / 1000;
            py[k] = cy + sin[k] * rad / 1000;
        }
        if (on)
        {
            for (int i = 0; i < 10; i++)
            {
                int j = (i + 1) % 10;
                g.fillTriangle(cx, cy, px[i], py[i], px[j], py[j]);
            }
        }
        else
        {
            for (int i = 0; i < 10; i++)
            {
                int j = (i + 1) % 10;
                g.drawLine(px[i], py[i], px[j], py[j]);
            }
        }
    }
}
