package rt.net;

/** Small helpers for reading the server's pages as text. */
public final class Markup
{
    private Markup() { }

    /** The text between {@code open} and {@code close} after {@code from}, or null. */
    public static String between(String s, String open, String close, int from)
    {
        int a = s.indexOf(open, from);
        if (a < 0) { return null; }
        a += open.length();
        int b = s.indexOf(close, a);
        return b < 0 ? null : s.substring(a, b);
    }

    /** Last index of {@code needle} that starts at or before {@code from}; CLDC has no String.lastIndexOf(String, int). */
    public static int lastIndexOf(String s, String needle, int from)
    {
        for (int i = Math.min(from, s.length() - needle.length()); i >= 0; i--)
        {
            if (s.startsWith(needle, i)) { return i; }
        }
        return -1;
    }

    public static String text(String html)
    {
        StringBuffer out = new StringBuffer(html.length());
        boolean tag = false;
        for (int i = 0; i < html.length(); i++)
        {
            char c = html.charAt(i);
            if (c == '<') { tag = true; }
            else if (c == '>') { tag = false; }
            else if (!tag) { out.append(c); }
        }
        return unescape(out.toString()).trim();
    }

    public static String unescape(String s)
    {
        if (s.indexOf('&') < 0) { return s; }
        StringBuffer out = new StringBuffer(s.length());
        int i = 0;
        while (i < s.length())
        {
            char c = s.charAt(i);
            int semi = c == '&' ? s.indexOf(';', i + 1) : -1;
            if (semi < 0 || semi - i > 9) { out.append(c); i++; continue; }
            String e = s.substring(i + 1, semi);
            String r = null;
            if (e.equals("amp")) { r = "&"; }
            else if (e.equals("lt")) { r = "<"; }
            else if (e.equals("gt")) { r = ">"; }
            else if (e.equals("quot")) { r = "\""; }
            else if (e.equals("apos")) { r = "'"; }
            else if (e.equals("nbsp")) { r = " "; }
            else if (e.startsWith("#"))
            {
                try
                {
                    int code = e.startsWith("#x") || e.startsWith("#X")
                            ? Integer.parseInt(e.substring(2), 16)
                            : Integer.parseInt(e.substring(1));
                    if (code > 0 && code < 0x10000) { r = String.valueOf((char) code); }
                }
                catch (NumberFormatException ignored) { }
            }
            if (r == null) { out.append(c); i++; }
            else { out.append(r); i = semi + 1; }
        }
        return out.toString();
    }
}
