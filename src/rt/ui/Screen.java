package rt.ui;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;

/**
 * Base of every screen: full-screen canvas, a slim title, a soft-key bar the
 * app draws itself, and a small pop-up menu. Left key is the way out, right key
 * the main action, as on the phone's own apps.
 */
public abstract class Screen extends Canvas
{
    private static final int KEY_LEFT_SOFT = -6;
    private static final int KEY_RIGHT_SOFT = -7;
    private static final int KEY_ENTER = -5;

    protected String title = "";
    protected String left = "";
    protected String right = "";
    protected int width;
    protected int height;
    /** Content area, filled in by paint. */
    protected int bodyTop;
    protected int bodyBottom;

    private String[] menu;
    private int menuAt;

    protected Screen(String title)
    {
        this.title = title;
        setFullScreenMode(true);
    }

    // ----------------------------------------------------------- subclass API

    protected abstract void paintBody(Graphics g, int top, int bottom);

    /** @param action a Canvas game action (UP, DOWN, LEFT, RIGHT, FIRE) */
    protected abstract void onAction(int action, int keyCode);

    protected void onLeft() { }

    protected void onRight() { }

    protected void onMenu(int item) { }

    protected void onDigit(int digit) { }

    /** Any other key (the side volume keys, if the phone passes them on). */
    protected void onOther(int keyCode) { }

    /** The phone's C (clear) key. */
    protected void onClear() { }

    // ------------------------------------------------------------------ menu

    protected void openMenu(String[] items)
    {
        menu = items;
        menuAt = 0;
        repaint();
    }

    protected boolean menuOpen() { return menu != null; }

    // ----------------------------------------------------------------- paint

    protected final void paint(Graphics g)
    {
        width = getWidth();
        height = getHeight();
        g.setColor(Theme.BG);
        g.fillRect(0, 0, width, height);

        int headerH = Theme.TITLE.getHeight() + 8;
        g.setFont(Theme.TITLE);
        g.setColor(Theme.TEXT);
        g.drawString(Theme.fit(title, Theme.TITLE, width - 16), 8, 4, Graphics.TOP | Graphics.LEFT);
        g.setColor(Theme.ACCENT);
        g.fillRect(0, headerH - 2, 28, 2);
        g.setColor(Theme.LINE);
        g.fillRect(28, headerH - 1, width - 28, 1);

        int footerH = Theme.SMALL.getHeight() + 10;
        bodyTop = headerH;
        bodyBottom = height - footerH;
        g.setClip(0, bodyTop, width, bodyBottom - bodyTop);
        paintBody(g, bodyTop, bodyBottom);
        g.setClip(0, 0, width, height);

        g.setColor(Theme.SURFACE);
        g.fillRect(0, bodyBottom, width, footerH);
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        g.drawString(left, 8, bodyBottom + 5, Graphics.TOP | Graphics.LEFT);
        g.setColor(Theme.TEXT);
        g.drawString(right, width - 8, bodyBottom + 5, Graphics.TOP | Graphics.RIGHT);

        if (menu != null) { paintMenu(g); }
    }

    private void paintMenu(Graphics g)
    {
        int rowH = Theme.BODY.getHeight() + 10;
        int w = width - 24;
        int h = rowH * menu.length;
        int x = 12;
        int y = bodyBottom - h - 6;
        g.setColor(Theme.LINE);
        g.fillRect(x - 1, y - 1, w + 2, h + 2);
        g.setColor(Theme.SURFACE);
        g.fillRect(x, y, w, h);
        g.setFont(Theme.BODY);
        for (int i = 0; i < menu.length; i++)
        {
            int ry = y + i * rowH;
            if (i == menuAt)
            {
                g.setColor(Theme.ACCENT);
                g.fillRect(x, ry, w, rowH);
                g.setColor(Theme.ON_ACCENT);
            }
            else { g.setColor(Theme.TEXT); }
            g.drawString(menu[i], x + 10, ry + 5, Graphics.TOP | Graphics.LEFT);
        }
    }

    // ------------------------------------------------------------------ keys

    protected final void keyPressed(int keyCode) { key(keyCode); }

    protected final void keyRepeated(int keyCode)
    {
        int action = getGameAction(keyCode);
        if (menu == null && (action == UP || action == DOWN)) { key(keyCode); }
    }

    private void key(int keyCode)
    {
        if (menu != null)
        {
            int action = keyCode == KEY_ENTER ? FIRE : getGameAction(keyCode);
            if (keyCode == KEY_LEFT_SOFT || keyCode == KEY_RIGHT_SOFT) { menu = null; }
            else if (action == UP) { menuAt = (menuAt + menu.length - 1) % menu.length; }
            else if (action == DOWN) { menuAt = (menuAt + 1) % menu.length; }
            else if (action == FIRE)
            {
                int chosen = menuAt;
                menu = null;
                repaint();
                onMenu(chosen);
                return;
            }
            repaint();
            return;
        }
        if (keyCode == -8) { onClear(); return; }
        if (keyCode == KEY_LEFT_SOFT) { onLeft(); return; }
        if (keyCode == KEY_RIGHT_SOFT) { onRight(); return; }
        if (keyCode >= KEY_NUM0 && keyCode <= KEY_NUM9) { onDigit(keyCode - KEY_NUM0); return; }
        int action = keyCode == KEY_ENTER ? FIRE : getGameAction(keyCode);
        if (action != 0) { onAction(action, keyCode); } else { onOther(keyCode); }
    }

    protected final void pointerPressed(int x, int y) { }
}
