package rt.model;

/** One playable item from a search: what the lists show and the player needs. */
public final class Track
{
    public final String id;
    public final String title;
    public final String channel;
    /** "3:41" as the site wrote it, or empty. */
    public final String duration;
    /** Views and age ("1.2M views - 4 yrs ago"), or empty. */
    public final String info;

    public Track(String id, String title, String channel, String duration, String info)
    {
        this.id = id;
        this.title = title == null ? "" : title;
        this.channel = channel == null ? "" : channel;
        this.duration = duration == null ? "" : duration;
        this.info = info == null ? "" : info;
    }

    /** The bundled test song id, only present in test builds. */
    public static final String SAMPLE = "selftest";

    public static boolean isSample(String id) { return SAMPLE.equals(id); }

    /** Length in seconds from the text, 0 when unknown. */
    public int seconds()
    {
        int total = 0;
        int part = 0;
        for (int i = 0; i < duration.length(); i++)
        {
            char c = duration.charAt(i);
            if (c >= '0' && c <= '9') { part = part * 10 + (c - '0'); }
            else if (c == ':') { total = total * 60 + part; part = 0; }
            else { return 0; }
        }
        return duration.length() == 0 ? 0 : total * 60 + part;
    }
}
