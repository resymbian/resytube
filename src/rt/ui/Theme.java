package rt.ui;

import javax.microedition.lcdui.Font;

/** One dark palette with a single accent, and the three type sizes the app uses. */
public final class Theme
{
    public static final int BG = 0x101114;
    public static final int SURFACE = 0x1B1D22;
    public static final int LINE = 0x2A2D33;
    public static final int TEXT = 0xF1F2F4;
    public static final int MUTED = 0x9AA0A8;
    public static final int ACCENT = 0xFF6B4A;
    public static final int ON_ACCENT = 0x15171B;
    public static final int ERROR = 0xFF8A80;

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
