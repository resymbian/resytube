package rt.net;

import java.io.IOException;

import rt.model.Page;
import rt.model.Track;

/**
 * The S60Tube site as a music source. It is plain server-rendered pages, so the
 * search results are read out of the HTML; every selector lives here and the
 * rest of the app never sees a tag.
 */
public final class S60Tube
{
    public static final String DEFAULT_SERVER = "http://s60tube.io.vn";
    private static final int PAGE_LIMIT = 200 * 1024;
    private static final String CARD = "padding-top:8px;padding-bottom:8px;border-bottom:1px solid #ddd";

    private String server;

    public S60Tube(String server) { setServer(server); }

    public void setServer(String value)
    {
        String s = value == null ? "" : value.trim();
        while (s.endsWith("/")) { s = s.substring(0, s.length() - 1); }
        server = s.length() == 0 ? DEFAULT_SERVER : s;
    }

    public String server() { return server; }

    public Page search(String query) throws IOException
    {
        String url = server + "/search?q=" + Http.encode(query.trim());
        return parse(Http.getText(url, PAGE_LIMIT));
    }

    public Page more(String nextPath) throws IOException
    {
        return parse(Http.getText(Http.absolute(server, nextPath), PAGE_LIMIT));
    }

    /** The MP3 stream of a track: plain HTTP, 128 kbit/s, seekable by range. */
    public String streamUrl(Track track) { return server + "/audioplayback?v=" + track.id; }

    /**
     * The same stream with a file extension on the end: some phones decide what a player address is by its
     * last characters and refuse one without ".mp3" ("Could not create player"). The server ignores the extra part.
     */
    public String playUrl(Track track) { return streamUrl(track) + "&f=.mp3"; }

    /** Small cover for lists (120x90) over plain HTTP. */
    public static String thumbUrl(String id) { return "http://img.youtube.com/vi/" + id + "/default.jpg"; }

    /** Larger cover for the player (320x180). */
    public static String coverUrl(String id) { return "http://img.youtube.com/vi/" + id + "/mqdefault.jpg"; }

    public static Page parse(String html)
    {
        Page page = new Page();
        int at = html.indexOf(CARD);
        while (at >= 0)
        {
            int next = html.indexOf(CARD, at + CARD.length());
            Track t = card(html.substring(at, next < 0 ? html.length() : next));
            if (t != null && !has(page, t.id)) { page.tracks.addElement(t); }
            at = next;
        }
        int nav = html.indexOf("action=next");
        if (nav >= 0)
        {
            int start = Markup.lastIndexOf(html, "href=\"", nav);
            int end = start < 0 ? -1 : html.indexOf('"', start + 6);
            if (start >= 0 && end > start) { page.next = Markup.unescape(html.substring(start + 6, end)); }
        }
        return page;
    }

    private static boolean has(Page page, String id)
    {
        for (int i = 0; i < page.tracks.size(); i++)
        {
            if (((Track) page.tracks.elementAt(i)).id.equals(id)) { return true; }
        }
        return false;
    }

    private static Track card(String block)
    {
        String id = Markup.between(block, "href=\"/audio/", "\"", 0);
        if (id == null || id.length() == 0) { return null; }
        String title = Markup.between(block, "display:block;padding-bottom:2px\">", "</a>", 0);
        if (title == null) { return null; }
        String duration = Markup.between(block, "background-color:#212529;border:1px solid #212529;padding:1px 4px\">", "</span>", 0);
        String info = Markup.between(block, "font-size:small;color:#666;padding-bottom:2px\">", "</div>", 0);
        String channel = null;
        int ch = block.indexOf("href=\"/channel/");
        if (ch >= 0)
        {
            int gt = block.indexOf('>', ch);
            int end = gt < 0 ? -1 : block.indexOf("</a>", gt);
            if (end > gt) { channel = block.substring(gt + 1, end); }
        }
        return new Track(id, Markup.text(title),
                channel == null ? "" : Markup.text(channel),
                duration == null ? "" : Markup.text(duration),
                info == null ? "" : Markup.text(info).replace('\u2022', '-'));
    }
}
