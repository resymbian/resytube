package rt.ui;

import javax.microedition.lcdui.Graphics;

/** A vertical list with a cursor; subclasses say how a row looks and what it does. */
public abstract class ListScreen extends Screen
{
    protected int selected;
    private int top;

    protected ListScreen(String title) { super(title); }

    protected abstract int count();

    protected abstract int rowHeight();

    protected abstract void paintRow(Graphics g, int i, int y, boolean focused);

    protected abstract void onSelect(int i);

    protected final void paintBody(Graphics g, int bodyTop, int bodyBottom)
    {
        int rowH = rowHeight();
        int n = count();
        int visible = Math.max(1, (bodyBottom - bodyTop) / rowH);
        if (selected >= n) { selected = Math.max(0, n - 1); }
        if (selected < top) { top = selected; }
        if (selected >= top + visible) { top = selected - visible + 1; }
        for (int r = 0; r <= visible && top + r < n; r++)
        {
            int i = top + r;
            int y = bodyTop + r * rowH;
            boolean focused = i == selected;
            if (focused)
            {
                g.setColor(Theme.SURFACE);
                g.fillRect(0, y, width, rowH);
                g.setColor(Theme.ACCENT);
                g.fillRect(0, y, 3, rowH);
            }
            else
            {
                g.setColor(Theme.LINE);
                g.fillRect(12, y + rowH - 1, width - 24, 1);
            }
            paintRow(g, i, y, focused);
        }
        if (n > visible)
        {
            int trackH = bodyBottom - bodyTop - 4;
            int thumbH = Math.max(8, trackH * visible / n);
            int thumbY = bodyTop + 2 + (trackH - thumbH) * top / Math.max(1, n - visible);
            g.setColor(Theme.LINE);
            g.fillRect(width - 3, thumbY, 2, thumbH);
        }
        paintEmpty(g, bodyTop, bodyBottom);
    }

    /** What to show when there are no rows. */
    protected void paintEmpty(Graphics g, int bodyTop, int bodyBottom) { }

    protected void onAction(int action, int keyCode)
    {
        int n = count();
        if (n == 0) { return; }
        if (action == UP) { selected = selected == 0 ? n - 1 : selected - 1; repaint(); }
        else if (action == DOWN) { selected = selected == n - 1 ? 0 : selected + 1; repaint(); }
        else if (action == FIRE) { onSelect(selected); }
        else { onSide(action); }
    }

    /** Left/right on a row; ignored by default. */
    protected void onSide(int action) { }

    protected final int visibleRows() { return Math.max(1, (bodyBottom - bodyTop) / rowHeight()); }

    protected final int firstRow() { return top; }
}
