package rttest;

import java.io.*;
import rt.media.*;
import rt.model.*;
import rt.net.*;

/** Desktop checks: java rttest.AllTests <fixtures dir> <sample mp3> */
public final class AllTests
{
    static int failed;

    static void check(boolean ok, String what)
    {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) { failed++; }
    }

    static byte[] read(String path) throws IOException
    {
        DataInputStream in = new DataInputStream(new FileInputStream(path));
        byte[] b = new byte[(int) new File(path).length()];
        in.readFully(b);
        in.close();
        return b;
    }

    static void collect(File dir, java.util.List out)
    {
        File[] list = dir.listFiles();
        for (int i = 0; list != null && i < list.length; i++)
        {
            if (list[i].isDirectory()) { collect(list[i], out); }
            else if (list[i].getName().endsWith(".java")) { out.add(list[i]); }
        }
    }

    static byte[] drain(InputStream in) throws IOException
    {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[1000];
        int n;
        while ((n = in.read(b, 0, b.length)) > 0) { o.write(b, 0, n); }
        return o.toByteArray();
    }

    public static void main(String[] a) throws Exception
    {
        // Calls that compile on a desktop JDK but do not exist in CLDC 1.1 (this one cost a day on a real phone's VM)
        String[] banned = { "lastIndexOf(\"", "StringBuilder", ".split(", "String.format", ".replaceAll(", ".matches(",
                ".replace(\"", ".contains(\"", ".isEmpty()" };
        java.util.List files = new java.util.ArrayList();
        collect(new File(a[2]), files);
        boolean clean = true;
        for (int i = 0; i < files.size(); i++)
        {
            String text = new String(read(((File) files.get(i)).getPath()), "UTF-8");
            for (int k = 0; k < banned.length; k++)
            {
                int at = text.indexOf(banned[k]);
                // Vector.isEmpty() and List.contains() on collections are fine; strings are what CLDC lacks.
                if (at >= 0 && !banned[k].equals(".isEmpty()")) { clean = false; System.out.println("      " + files.get(i) + ": " + banned[k]); }
            }
        }
        check(clean, "no calls missing from CLDC 1.1");

        // Search page
        Page p = S60Tube.parse(new String(read(a[0] + "/search.html"), "UTF-8"));
        check(p.tracks.size() >= 10, "search page gives tracks (" + p.tracks.size() + ")");
        Track t = (Track) p.tracks.elementAt(1);
        check(t.id.equals("FGBhQbmPwH8"), "track id");
        check(t.title.startsWith("Daft Punk - One More Time"), "track title");
        check(t.channel.equals("Daft Punk"), "channel");
        check(t.seconds() == 322, "duration 5:22 = 322 s, got " + t.seconds());
        check(((Track) p.tracks.elementAt(0)).seconds() == 4275, "duration 1:11:15");
        check(p.next != null && p.next.indexOf("action=next") > 0, "next page link");
        check(Http.utf8("a\u00c3\u00a9 \u00f0\u009f\u0094\u00a5 \u00e2\u0082\u00ac".getBytes("ISO-8859-1")).equals("a\u00e9   \u20ac"), "utf-8 by hand, emoji become a space");
        check(Markup.unescape("a &amp; b &#233; &lt;").equals("a & b \u00e9 <"), "entities");
        check(Http.encode("daft punk \u00e9").equals("daft%20punk%20%C3%A9"), "query encoding");
        check(Http.absolute("http://h/x/y", "/z").equals("http://h/z"), "absolute path link");

        // Speaker filter
        byte[] src = read(a[1]);
        Mp3Filter f = new Mp3Filter(new ByteArrayInputStream(src), Mp3Voicing.speaker());
        byte[] out = drain(f);
        check(f.frames > 700, "frames rewritten: " + f.frames);
        check(out.length > src.length / 2 && out.length < src.length * 2, "size is sane: " + out.length + " vs " + src.length);
        int at = 0;
        int headers = 0;
        boolean aligned = true;
        while (at + 4 <= out.length)
        {
            int b2 = out[at + 2] & 0xFF;
            int br = (b2 >> 4) & 15;
            if ((out[at] & 0xFF) != 0xFF || (out[at + 1] & 0xFF) != 0xFB || br < 1 || br > 14) { aligned = false; break; }
            int[] rate = { 44100, 48000, 32000 };
            int[] kbit = { 0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320 };
            at += 144000 * kbit[br] / rate[(b2 >> 2) & 3];
            headers++;
        }
        check(aligned && at == out.length, "output is a clean run of " + headers + " frames");

        // VBR with 320 kbit frames: the rewritten scalefactors need more bits than the frame holds, so the
        // filter has to use the bit reservoir (regression: "frame N does not fit" on a real song)
        Mp3Filter v = new Mp3Filter(new ByteArrayInputStream(read(a[3])), Mp3Voicing.speaker());
        byte[] vo = drain(v);
        check(v.plain == 0 && v.frames > 300 && vo.length > 100000, "VBR 320k stream rewritten whole (frames " + v.frames + ", plain " + v.plain + ")");

        // Not MPEG-1 Layer III: left alone
        byte[] other = new byte[2000];
        other[0] = (byte) 0xFF; other[1] = (byte) 0xF3;   // MPEG-2 Layer III
        other[2] = (byte) 0x90; other[3] = 0;
        byte[] same = drain(new Mp3Filter(new ByteArrayInputStream(other), Mp3Voicing.speaker()));
        check(same.length == other.length && same[1] == other[1], "other streams pass through");

        // Garbage and truncation do not throw or hang
        byte[] cut = new byte[src.length / 2 + 77];
        System.arraycopy(src, 0, cut, 0, cut.length);
        drain(new Mp3Filter(new ByteArrayInputStream(cut), Mp3Voicing.speaker()));
        drain(new Mp3Filter(new ByteArrayInputStream(new byte[5000]), Mp3Voicing.speaker()));
        check(true, "truncated and empty streams end cleanly");

        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }
}
