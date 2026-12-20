package rt.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;
import javax.microedition.io.SocketConnection;
import java.io.OutputStream;

/** The few HTTP reads the app needs, with a size cap and redirects. */
public final class Http
{
    private static final int TIMEOUT_REDIRECTS = 4;

    /** Where the last request was, for error messages. */
    public static volatile String stage = "";

    /** A browser-like agent: the site sits behind a CDN that turns plain Java agents away. */
    public static final String USER_AGENT = "Mozilla/5.0 (SymbianOS/9.2; U; Series60/3.1 NokiaE51/100.34.20; "
            + "Profile/MIDP-2.0 Configuration/CLDC-1.1) AppleWebKit/413 (KHTML, like Gecko) Safari/413";

    private Http() { }

    /**
     * A plain-HTTP read goes over a raw socket as HTTP/1.0, which keeps the
     * phone's own HTTP stack (and its chunked-encoding handling) out of the
     * way; anything else, or a socket that will not open, uses HttpConnection.
     */
    public static byte[] get(String url, int limit) throws IOException
    {
        String socketError = null;
        if (url.startsWith("http://"))
        {
            try { return viaSocket(url, limit); }
            catch (Throwable first)
            {
                String m = first.getMessage();
                if (m != null && m.startsWith("HTTP ")) { throw (IOException) first; }
                socketError = first.toString() + " at " + stage;
            }
        }
        try { return viaConnection(url, limit); }
        catch (Throwable second)
        {
            if (socketError == null) { throw second instanceof IOException ? (IOException) second : new IOException(second.toString()); }
            throw new IOException("socket: " + socketError + "; http: " + second + " at " + stage);
        }
    }

    private static byte[] viaSocket(String url, int limit) throws IOException
    {
        String target = url;
        for (int hop = 0; hop <= TIMEOUT_REDIRECTS; hop++)
        {
            int hostAt = 7;
            int slash = target.indexOf('/', hostAt);
            String host = slash < 0 ? target.substring(hostAt) : target.substring(hostAt, slash);
            String path = slash < 0 ? "/" : target.substring(slash);
            int port = 80;
            int colon = host.indexOf(':');
            if (colon >= 0)
            {
                try { port = Integer.parseInt(host.substring(colon + 1)); } catch (NumberFormatException ignored) { }
                host = host.substring(0, colon);
            }
            SocketConnection sc = null;
            OutputStream out = null;
            InputStream in = null;
            try
            {
                stage = "socket";
                sc = (SocketConnection) Connector.open("socket://" + host + ":" + port);
                out = sc.openOutputStream();
                out.write(("GET " + path + " HTTP/1.0\r\nHost: " + host + "\r\nUser-Agent: " + USER_AGENT
                        + "\r\nAccept: */*\r\nConnection: close\r\n\r\n").getBytes("US-ASCII"));
                out.flush();
                in = sc.openInputStream();
                stage = "headers";
                StringBuffer head = new StringBuffer();
                int matched = 0;
                while (matched < 4)
                {
                    int c = in.read();
                    if (c < 0) { throw new IOException("connection closed in the headers"); }
                    head.append((char) c);
                    if (head.length() > 8192) { throw new IOException("headers too long"); }
                    if ((matched == 0 || matched == 2) && c == '\r') { matched++; }
                    else if ((matched == 1 || matched == 3) && c == '\n') { matched++; }
                    else { matched = c == '\r' ? 1 : 0; }
                }
                String headers = head.toString();
                int sp = headers.indexOf(' ');
                if (sp < 0 || headers.length() < sp + 4) { throw new IOException("not an HTTP answer"); }
                int code = Integer.parseInt(headers.substring(sp + 1, sp + 4));
                if (code / 100 == 3)
                {
                    String lower = headers.toLowerCase();
                    int at = lower.indexOf("\nlocation:");
                    if (at < 0) { throw new IOException("redirect without a place to go"); }
                    int end = headers.indexOf('\r', at + 1);
                    target = absolute(target, headers.substring(at + 11, end < 0 ? headers.length() : end).trim());
                    if (!target.startsWith("http://")) { throw new IOException("redirect to " + target); }
                    continue;
                }
                if (code != 200) { throw new IOException("HTTP " + code); }
                stage = "body";
                ByteArrayOutputStream body = new ByteArrayOutputStream(8192);
                byte[] buffer = new byte[2048];
                int total = 0;
                while (true)
                {
                    int n = in.read(buffer);
                    if (n < 0) { break; }
                    total += n;
                    if (total > limit) { throw new IOException("response is over " + limit + " bytes"); }
                    body.write(buffer, 0, n);
                }
                return body.toByteArray();
            }
            finally
            {
                if (in != null) { try { in.close(); } catch (IOException ignored) { } }
                if (out != null) { try { out.close(); } catch (IOException ignored) { } }
                if (sc != null) { try { sc.close(); } catch (IOException ignored) { } }
            }
        }
        throw new IOException("too many redirects");
    }

    private static byte[] viaConnection(String url, int limit) throws IOException
    {
        String target = url;
        for (int hop = 0; hop <= TIMEOUT_REDIRECTS; hop++)
        {
            HttpConnection c = null;
            InputStream in = null;
            try
            {
                stage = "open";
                c = (HttpConnection) Connector.open(target);
                c.setRequestMethod(HttpConnection.GET);
                c.setRequestProperty("User-Agent", USER_AGENT);
                c.setRequestProperty("Accept", "*/*");
                stage = "request";
                int code = c.getResponseCode();
                stage = "headers";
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
                stage = "body";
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
        return utf8(get(url, limit));
    }

    /**
     * UTF-8 to a String by hand. Some phones' own decoder throws on characters
     * outside the basic plane (emoji in titles), so those become a space here.
     */
    public static String utf8(byte[] b)
    {
        StringBuffer out = new StringBuffer(b.length);
        int i = 0;
        while (i < b.length)
        {
            int c = b[i] & 0xFF;
            if (c < 0x80) { out.append((char) c); i++; }
            else if (c >= 0xC2 && c < 0xE0 && i + 1 < b.length)
            {
                out.append((char) (((c & 0x1F) << 6) | (b[i + 1] & 0x3F)));
                i += 2;
            }
            else if (c >= 0xE0 && c < 0xF0 && i + 2 < b.length)
            {
                out.append((char) (((c & 0x0F) << 12) | ((b[i + 1] & 0x3F) << 6) | (b[i + 2] & 0x3F)));
                i += 3;
            }
            else if (c >= 0xF0 && c < 0xF8) { out.append(' '); i += 4; }
            else { out.append('?'); i++; }
        }
        return out.toString();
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
