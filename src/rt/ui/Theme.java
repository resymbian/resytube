package rt.ui;

import javax.microedition.lcdui.Font;

/** A dark and a light palette, each with a single accent, and the three type sizes the app uses. */
public final class Theme
{
    public static int BG, SURFACE, LINE, TEXT, MUTED, ACCENT, ON_ACCENT, ERROR;

    static { apply(false); }

    /** Switches every colour at once; screens read the fields each time they paint. */
    public static void apply(boolean light)
    {
        if (light)
        {
            BG = 0xFAFAF8; SURFACE = 0xECEBE7; LINE = 0xD4D2CC; TEXT = 0x1B1C1F;
            MUTED = 0x5F646B; ACCENT = 0xD9482A; ON_ACCENT = 0xFFFFFF; ERROR = 0xB3261E;
        }
        else
        {
            BG = 0x101114; SURFACE = 0x1B1D22; LINE = 0x2A2D33; TEXT = 0xF1F2F4;
            MUTED = 0x9AA0A8; ACCENT = 0xFF6B4A; ON_ACCENT = 0x15171B; ERROR = 0xFF8A80;
        }
    }

    public static final Font TITLE = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
    public static final Font BODY = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
    public static final Font SMALL = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_SMALL);

    private Theme() { }

    /** The text cut to fit {@code width} pixels, with an ellipsis if it had to be. */
    public static String fit(String s, Font f, int width)
    {
        if (s == null) { return ""; }
        if (f.stringWidth(s) <= width) { return s; }
        int end = s.length();
        while (end > 1 && f.stringWidth(s.substring(0, end) + "...") > width) { end--; }
        return s.substring(0, end) + "...";
    }

    public static String clock(long ms)
    {
        long s = ms / 1000;
        long m = s / 60;
        long h = m / 60;
        String ss = (s % 60 < 10 ? "0" : "") + (s % 60);
        if (h > 0) { return h + ":" + (m % 60 < 10 ? "0" : "") + (m % 60) + ":" + ss; }
        return m + ":" + ss;
    }
}
