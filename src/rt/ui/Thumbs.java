package rt.ui;

import java.util.Vector;

import javax.microedition.lcdui.Image;

import rt.net.Http;
import rt.net.S60Tube;

/**
 * Cover pictures. A request returns what is in the cache and queues the rest
 * for one background thread, so a list never waits on the network and never
 * has more than a handful of images in memory.
 */
public final class Thumbs implements Runnable
{
    private static final int MAX = 16;

    public interface Listener { void thumbReady(); }

    private final Vector ids = new Vector();
    private final Vector images = new Vector();
    private final Vector wanted = new Vector();
    private final Vector failed = new Vector();
    private final Listener listener;
    private final int side;
    private final boolean wide;
    private boolean running;

    /** @param wide true for the large cover (fit to {@code side} wide), false for square thumbs */
    public Thumbs(Listener listener, int side, boolean wide)
    {
        this.listener = listener;
        this.side = side;
        this.wide = wide;
    }

    public synchronized Image get(String id)
    {
        int at = ids.indexOf(id);
        if (at >= 0) { return (Image) images.elementAt(at); }
        if (!failed.contains(id) && !wanted.contains(id))
        {
            wanted.addElement(id);
            if (!running) { running = true; new Thread(this).start(); }
        }
        return null;
    }

    public synchronized void clearQueue() { wanted.removeAllElements(); }

    public void run()
    {
        while (true)
        {
            String id;
            synchronized (this)
            {
                if (wanted.isEmpty()) { running = false; return; }
                // The newest request first: that is the row the reader is on.
                id = (String) wanted.elementAt(wanted.size() - 1);
                wanted.removeElementAt(wanted.size() - 1);
            }
            Image image = null;
            try
            {
                byte[] data = Http.get(wide ? S60Tube.coverUrl(id) : S60Tube.thumbUrl(id), 64 * 1024);
                image = scale(Image.createImage(data, 0, data.length));
            }
            catch (Throwable t) { image = null; }
            synchronized (this)
            {
                if (image == null) { failed.addElement(id); }
                else
                {
                    if (ids.size() >= MAX) { ids.removeElementAt(0); images.removeElementAt(0); }
                    ids.addElement(id);
                    images.addElement(image);
                }
            }
            if (image != null) { listener.thumbReady(); }
        }
    }

    /** Square centre crop for thumbs; proportional fit for the cover. */
    private Image scale(Image src)
    {
        int sw = src.getWidth();
        int sh = src.getHeight();
        int dw;
        int dh;
        int cropX = 0;
        int cropY = 0;
        int cw = sw;
        int ch = sh;
        if (wide) { dw = side; dh = Math.max(1, sh * side / sw); }
        else
        {
            dw = side; dh = side;
            if (sw > sh) { cw = sh; cropX = (sw - sh) / 2; } else { ch = sw; cropY = (sh - sw) / 2; }
        }
        int[] row = new int[sw];
        int[] out = new int[dw * dh];
        for (int y = 0; y < dh; y++)
        {
            src.getRGB(row, 0, sw, 0, cropY + y * ch / dh, sw, 1);
            for (int x = 0; x < dw; x++) { out[y * dw + x] = row[cropX + x * cw / dw]; }
        }
        return Image.createRGBImage(out, dw, dh, false);
    }
}
