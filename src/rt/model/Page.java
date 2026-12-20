package rt.model;

import java.util.Vector;

/** One page of search results and the link to the next one. */
public final class Page
{
    public final Vector tracks = new Vector();
    /** Path of the next page on the server, or null on the last page. */
    public String next;
}
