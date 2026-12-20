package rt.media;

/**
 * How the music is reshaped for a small phone speaker.
 *
 * A phone speaker gives almost nothing below 200 Hz, and the bass it is fed
 * only costs headroom and rattles the case. So the deepest bands are turned
 * down and the whole signal is raised by what that freed. The numbers are in
 * dB; the filter turns them into MP3 scalefactor steps (3 dB each, 6 dB when
 * the stream uses the coarse scale) and global-gain steps (1.5 dB each).
 */
public final class Mp3Voicing
{
    /** Cut per long-block scalefactor band, bands 0..: 0-150 Hz, 150-300 Hz, ... at 44.1 kHz. */
    public final int[] longCut;
    /** Cut for the first short-block bands (each covers a wider range). */
    public final int[] shortCut;
    /** Gain added to every granule, in dB. */
    public final int gainDb;
    /** How much of a granule's distance from the running average level is evened out, in sixteenths (0 = off). */
    public final int leveling;

    public Mp3Voicing(int[] longCut, int[] shortCut, int gainDb, int leveling)
    {
        this.leveling = leveling;
        this.longCut = longCut;
        this.shortCut = shortCut;
        this.gainDb = gainDb;
    }

    /** The built-in voicing for the Nokia's speaker. */
    public static Mp3Voicing speaker()
    {
        return new Mp3Voicing(new int[] { 18, 12, 7, 4, 2 }, new int[] { 9, 3 }, 4, 8);
    }
}
