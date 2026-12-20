package rt.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;

/** The few HTTP reads the app needs, with a size cap and redirects. */
public final class Http
{
    private static final int TIMEOUT_REDIRECTS = 4;

    private Http() { }

    public static byte[] get(String url, int limit) throws IOException
    {
        String target = url;
        for (int hop = 0; hop <= TIMEOUT_REDIRECTS; hop++)
        {
            HttpConnection c = null;
            InputStream in = null;
            try
            {
                c = (HttpConnection) Connector.open(target);
                c.setRequestMethod(HttpConnection.GET);
                c.setRequestProperty("User-Agent", "ResyTube/0.1");
                c.setRequestProperty("Accept", "*/*");
                int code = c.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308)
                {
                    String location = c.getHeaderField("Location");
                    if (location == null || location.length() == 0)
                    {
                        throw new IOException("redirect without a place to go");
                    }
                    target = absolute(target, location);
                    continue;
                }
                if (code != 200) { throw new IOException("HTTP " + code); }
                in = c.openInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
                byte[] buffer = new byte[4096];
                int total = 0;
                while (true)
                {
                    int n = in.read(buffer);
                    if (n < 0) { break; }
                    total += n;
                    if (total > limit) { throw new IOException("response is over " + limit + " bytes"); }
                    out.write(buffer, 0, n);
                }
                return out.toByteArray();
            }
            finally
            {
                if (in != null) { try { in.close(); } catch (IOException ignored) { } }
                if (c != null) { try { c.close(); } catch (IOException ignored) { } }
            }
        }
        throw new IOException("too many redirects");
    }

    public static String getText(String url, int limit) throws IOException
    {
        byte[] data = get(url, limit);
        try { return new String(data, "UTF-8"); }
        catch (java.io.UnsupportedEncodingException e) { return new String(data); }
    }

    /** Resolve a link that may be a path against the page it came from. */
    public static String absolute(String base, String link)
    {
        if (link.startsWith("http://") || link.startsWith("https://")) { return link; }
        int scheme = base.indexOf("://");
        int hostEnd = base.indexOf('/', scheme < 0 ? 0 : scheme + 3);
        String origin = hostEnd < 0 ? base : base.substring(0, hostEnd);
        if (link.startsWith("/")) { return origin + link; }
        int slash = base.lastIndexOf('/');
        return (slash > scheme + 2 ? base.substring(0, slash + 1) : origin + "/") + link;
    }

    /** Percent-encode for a query value (UTF-8). */
    public static String encode(String s)
    {
        byte[] bytes;
        try { bytes = s.getBytes("UTF-8"); }
        catch (java.io.UnsupportedEncodingException e) { bytes = s.getBytes(); }
        StringBuffer out = new StringBuffer(bytes.length * 3);
        for (int i = 0; i < bytes.length; i++)
        {
            int b = bytes[i] & 0xFF;
            if ((b >= 'a' && b <= 'z') || (b >= 'A' && b <= 'Z') || (b >= '0' && b <= '9')
                    || b == '-' || b == '_' || b == '.' || b == '~')
            {
                out.append((char) b);
            }
            else
            {
                out.append('%').append("0123456789ABCDEF".charAt(b >> 4))
                        .append("0123456789ABCDEF".charAt(b & 15));
            }
        }
        return out.toString();
    }
}
