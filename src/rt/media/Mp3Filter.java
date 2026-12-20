package rt.media;

import java.io.IOException;
import java.io.InputStream;

/**
 * Reshapes an MPEG-1 Layer III stream for a small speaker without decoding it.
 *
 * Each granule carries its own scalefactors and a global gain, and both can be
 * rewritten while the Huffman-coded spectrum is copied bit for bit. Raising the
 * scalefactors of the lowest bands turns them down, and raising the global gain
 * lifts everything by the headroom that frees. The output frames do not use the
 * bit reservoir, so each one stands alone, and a frame gets whatever bit rate
 * it needs. Anything that is not MPEG-1 Layer III goes through untouched.
 */
public final class Mp3Filter extends InputStream
{
    private static final int[] BITRATE = { 0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320 };
    private static final int[] RATE = { 44100, 48000, 32000 };
    private static final int[] SLEN1 = { 0, 0, 0, 0, 3, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4 };
    private static final int[] SLEN2 = { 0, 1, 2, 3, 0, 1, 2, 3, 1, 2, 3, 1, 2, 3, 2, 3 };
    private static final int[] SCFSI_FROM = { 0, 6, 11, 16 };
    private static final int[] SCFSI_TO = { 6, 11, 16, 21 };
    private static final int RESERVOIR = 1024;

    private final InputStream src;
    private final Mp3Voicing voicing;
    private final int gainSteps;

    private byte[] pending = new byte[4];
    private int pendingLen;
    private boolean started;
    private boolean checked;
    private boolean passthrough;
    private boolean ended;

    /** Main-data bytes of recent frames; res[0] is stream byte {@code resBase}. */
    private byte[] res = new byte[0];
    private int resBase;

    private byte[] out = new byte[0];
    private int outPos;

    /** Frames rewritten, and frames that had to be left plain. For tests and logs. */
    public int frames;
    public int plain;

    public Mp3Filter(InputStream src, Mp3Voicing voicing)
    {
        this.src = src;
        this.voicing = voicing;
        this.gainSteps = (voicing.gainDb * 2 + 1) / 3;
    }

    // ------------------------------------------------------------ InputStream

    public int read() throws IOException
    {
        while (outPos >= out.length)
        {
            if (!fill()) { return -1; }
        }
        return out[outPos++] & 0xFF;
    }

    public int read(byte[] b, int off, int len) throws IOException
    {
        if (len == 0) { return 0; }
        while (outPos >= out.length)
        {
            if (!fill()) { return -1; }
        }
        int n = Math.min(len, out.length - outPos);
        System.arraycopy(out, outPos, b, off, n);
        outPos += n;
        return n;
    }

    public int available() { return out.length - outPos; }

    public void close() throws IOException { src.close(); }

    // ---------------------------------------------------------------- frames

    private boolean fill() throws IOException
    {
        if (ended) { return false; }
        if (passthrough)
        {
            byte[] chunk = new byte[2048];
            int n = pendingLen > 0 ? takePending(chunk) : src.read(chunk);
            if (n <= 0) { ended = true; return false; }
            out = new byte[n];
            System.arraycopy(chunk, 0, out, 0, n);
            outPos = 0;
            return true;
        }
        if (!started) { started = true; skipTag(); }
        int h0;
        int h1;
        int h2;
        int h3;
        h0 = next(); h1 = next(); h2 = next(); h3 = next();
        if (!checked)
        {
            checked = true;
            if (h3 >= 0 && isOtherMpeg(h0, h1))
            {
                // The stream starts with another MPEG version or layer: leave it alone.
                pending = new byte[] { (byte) h0, (byte) h1, (byte) h2, (byte) h3 };
                pendingLen = 4;
                passthrough = true;
                return fill();
            }
        }
        while (!(h3 < 0) && !valid(h0, h1, h2, h3))
        {
            h0 = h1; h1 = h2; h2 = h3; h3 = next();
        }
        if (h3 < 0) { ended = true; return false; }

        int bitrate = BITRATE[(h2 >> 4) & 15];
        int rate = RATE[(h2 >> 2) & 3];
        int pad = (h2 >> 1) & 1;
        int length = 144000 * bitrate / rate + pad;
        byte[] frame = new byte[length];
        frame[0] = (byte) h0; frame[1] = (byte) h1; frame[2] = (byte) h2; frame[3] = (byte) h3;
        int got = 4;
        while (got < length)
        {
            int n = src.read(frame, got, length - got);
            if (n < 0) { ended = true; return false; }
            got += n;
        }
        byte[] rewritten = rewrite(frame, h1, h2, h3, rate);
        if (rewritten == null) { ended = true; return false; }
        out = rewritten;
        outPos = 0;
        return true;
    }

    private int next() throws IOException
    {
        if (pendingLen > 0)
        {
            int b = pending[0] & 0xFF;
            System.arraycopy(pending, 1, pending, 0, pendingLen - 1);
            pendingLen--;
            return b;
        }
        return src.read();
    }

    private int takePending(byte[] chunk)
    {
        int n = pendingLen;
        System.arraycopy(pending, 0, chunk, 0, n);
        pendingLen = 0;
        return n;
    }

    private static boolean valid(int b0, int b1, int b2, int b3)
    {
        if (b0 != 0xFF || (b1 & 0xFE) != 0xFA) { return false; }   // sync, MPEG-1, Layer III
        int br = (b2 >> 4) & 15;
        int sr = (b2 >> 2) & 3;
        return br >= 1 && br <= 14 && sr <= 2;
    }

    /** A sync word of another MPEG version or layer: a stream this filter must not touch. */
    private static boolean isOtherMpeg(int b0, int b1)
    {
        return b0 == 0xFF && (b1 & 0xE0) == 0xE0 && (b1 & 0xFE) != 0xFA;
    }

    /** An ID3v2 tag at the start is dropped: players do not need it and it can be large. */
    private void skipTag() throws IOException
    {
        int a = src.read();
        if (a != 'I') { pending[0] = (byte) a; pendingLen = a < 0 ? 0 : 1; return; }
        int b = src.read();
        int c = src.read();
        if (b != 'D' || c != '3')
        {
            pending = new byte[] { (byte) a, (byte) b, (byte) c, 0 };
            pendingLen = 3;
            return;
        }
        byte[] rest = new byte[7];
        int got = 0;
        while (got < 7)
        {
            int n = src.read(rest, got, 7 - got);
            if (n < 0) { return; }
            got += n;
        }
        long size = ((rest[3] & 0x7F) << 21) | ((rest[4] & 0x7F) << 14) | ((rest[5] & 0x7F) << 7) | (rest[6] & 0x7F);
        while (size > 0)
        {
            long n = src.skip(size);
            if (n <= 0)
            {
                if (src.read() < 0) { return; }
                n = 1;
            }
            size -= n;
        }
    }

    // ------------------------------------------------------------ one frame

    private static final class Granule
    {
        int p23, bigValues, gain, compress, switching, blockType, mixed;
        int[] table = new int[3];
        int[] subblock = new int[3];
        int region0, region1, preflag, scale, count1;
        long start;       // stream bit where this granule's data begins
        boolean present;  // the data was there to read
        int[] sf;         // scalefactors as read, long: 21, short: 36
        int part2;        // bits the scalefactors took
        boolean longType() { return switching == 0 || blockType != 2; }
        boolean shortType() { return switching == 1 && blockType == 2 && mixed == 0; }
    }

    private byte[] rewrite(byte[] frame, int h1, int h2, int h3, int rate) throws IOException
    {
        boolean crc = (h1 & 1) == 0;
        int mode = (h3 >> 6) & 3;
        int channels = mode == 3 ? 1 : 2;
        int sideLen = channels == 1 ? 17 : 32;
        int sideAt = 4 + (crc ? 2 : 0);
        int mainAt = sideAt + sideLen;
        if (mainAt > frame.length) { return new byte[0]; }

        // Side information.
        int bp = 0;
        int mdb = Bits.get(frame, 0, (long) sideAt * 8 + bp, 9); bp += 9;
        bp += channels == 1 ? 5 : 3;
        int[][] scfsi = new int[2][4];
        for (int ch = 0; ch < channels; ch++)
        {
            for (int i = 0; i < 4; i++) { scfsi[ch][i] = Bits.get(frame, 0, (long) (sideAt * 8 + bp), 1); bp++; }
        }
        Granule[][] g = new Granule[2][2];
        for (int gr = 0; gr < 2; gr++)
        {
            for (int ch = 0; ch < channels; ch++)
            {
                Granule x = new Granule();
                long base = (long) sideAt * 8;
                x.p23 = Bits.get(frame, 0, base + bp, 12); bp += 12;
                x.bigValues = Bits.get(frame, 0, base + bp, 9); bp += 9;
                x.gain = Bits.get(frame, 0, base + bp, 8); bp += 8;
                x.compress = Bits.get(frame, 0, base + bp, 4); bp += 4;
                x.switching = Bits.get(frame, 0, base + bp, 1); bp += 1;
                if (x.switching == 1)
                {
                    x.blockType = Bits.get(frame, 0, base + bp, 2); bp += 2;
                    x.mixed = Bits.get(frame, 0, base + bp, 1); bp += 1;
                    for (int i = 0; i < 2; i++) { x.table[i] = Bits.get(frame, 0, base + bp, 5); bp += 5; }
                    for (int i = 0; i < 3; i++) { x.subblock[i] = Bits.get(frame, 0, base + bp, 3); bp += 3; }
                }
                else
                {
                    for (int i = 0; i < 3; i++) { x.table[i] = Bits.get(frame, 0, base + bp, 5); bp += 5; }
                    x.region0 = Bits.get(frame, 0, base + bp, 4); bp += 4;
                    x.region1 = Bits.get(frame, 0, base + bp, 3); bp += 3;
                }
                x.preflag = Bits.get(frame, 0, base + bp, 1); bp += 1;
                x.scale = Bits.get(frame, 0, base + bp, 1); bp += 1;
                x.count1 = Bits.get(frame, 0, base + bp, 1); bp += 1;
                g[gr][ch] = x;
            }
        }

        // Main data joins the reservoir; granules are located relative to this frame.
        int mainLen = frame.length - mainAt;
        long frameStart = (long) resBase + res.length;
        append(frame, mainAt, mainLen);
        long pos = (frameStart - mdb) * 8;
        for (int gr = 0; gr < 2; gr++)
        {
            for (int ch = 0; ch < channels; ch++)
            {
                Granule x = g[gr][ch];
                x.start = pos;
                x.present = pos >= (long) resBase * 8 && x.p23 > 0;
                pos += x.p23;
            }
        }
        for (int gr = 0; gr < 2; gr++)
        {
            for (int ch = 0; ch < channels; ch++)
            {
                Granule x = g[gr][ch];
                if (x.present) { readScale(x, gr == 1 ? g[0][ch] : null, scfsi[ch]); }
            }
        }

        // Build the new granules.
        Bits.Writer data = new Bits.Writer();
        Bits.Writer side = new Bits.Writer();
        side.put(0, 9);                       // main_data_begin: no reservoir
        side.put(0, channels == 1 ? 5 : 3);   // private bits
        for (int ch = 0; ch < channels; ch++) { side.put(0, 4); }   // scfsi: every scalefactor is explicit
        for (int gr = 0; gr < 2; gr++)
        {
            for (int ch = 0; ch < channels; ch++)
            {
                putGranule(side, data, g[gr][ch]);
            }
        }
        int needed = 4 + sideLen + data.bytes();
        int pick = -1;
        for (int i = 1; i <= 14; i++)
        {
            if (144000 * BITRATE[i] / rate >= needed) { pick = i; break; }
        }
        if (pick < 0) { throw new IOException("frame does not fit"); }
        int total = 144000 * BITRATE[pick] / rate;
        byte[] outFrame = new byte[total];
        outFrame[0] = (byte) 0xFF;
        outFrame[1] = (byte) 0xFB;                                  // MPEG-1, Layer III, no CRC
        outFrame[2] = (byte) ((pick << 4) | (h2 & 0x0C));           // bit rate, sample rate, no padding
        outFrame[3] = (byte) h3;
        System.arraycopy(side.buf, 0, outFrame, 4, Math.min(sideLen, side.buf.length));
        System.arraycopy(data.buf, 0, outFrame, 4 + sideLen, data.bytes());
        frames++;
        trim();
        return outFrame;
    }

    private void append(byte[] a, int off, int len)
    {
        byte[] joined = new byte[res.length + len];
        System.arraycopy(res, 0, joined, 0, res.length);
        System.arraycopy(a, off, joined, res.length, len);
        res = joined;
    }

    private void trim()
    {
        if (res.length > RESERVOIR + 600)
        {
            int cut = res.length - RESERVOIR;
            byte[] keep = new byte[RESERVOIR];
            System.arraycopy(res, cut, keep, 0, RESERVOIR);
            res = keep;
            resBase += cut;
        }
    }

    private void readScale(Granule x, Granule first, int[] scfsi)
    {
        long at = x.start;
        int s1 = SLEN1[x.compress];
        int s2 = SLEN2[x.compress];
        if (x.longType())
        {
            x.sf = new int[21];
            for (int grp = 0; grp < 4; grp++)
            {
                boolean shared = first != null && first.sf != null && first.longType() && scfsi[grp] == 1;
                for (int i = SCFSI_FROM[grp]; i < SCFSI_TO[grp]; i++)
                {
                    if (shared) { x.sf[i] = first.sf[i]; continue; }
                    int len = i < 11 ? s1 : s2;
                    x.sf[i] = Bits.get(res, resBase, at, len);
                    at += len;
                }
            }
        }
        else if (x.shortType())
        {
            x.sf = new int[36];
            for (int i = 0; i < 36; i++)
            {
                int len = i < 18 ? s1 : s2;
                x.sf[i] = Bits.get(res, resBase, at, len);
                at += len;
            }
        }
        x.part2 = (int) (at - x.start);
    }

    private static int bitsFor(int v) { return v == 0 ? 0 : v <= 1 ? 1 : v <= 3 ? 2 : v <= 7 ? 3 : 4; }

    /** Writes one granule's side info and main data in their new form. */
    private void putGranule(Bits.Writer side, Bits.Writer data, Granule x)
    {
        int p23 = 0;
        int gain = x.gain;
        int compress = x.compress;
        if (x.present)
        {
            int[] sf = null;
            if (x.sf != null)
            {
                sf = new int[x.sf.length];
                int step = x.scale == 1 ? 6 : 3;
                for (int i = 0; i < sf.length; i++)
                {
                    int cut = 0;
                    if (x.longType() && i < voicing.longCut.length) { cut = voicing.longCut[i]; }
                    else if (x.shortType() && i / 3 < voicing.shortCut.length) { cut = voicing.shortCut[i / 3]; }
                    sf[i] = Math.min(15, x.sf[i] + (cut * 2 + step) / (2 * step));
                }
                int low = x.longType() ? 11 : 18;
                int max1 = 0;
                int max2 = 0;
                for (int i = 0; i < sf.length; i++)
                {
                    if (i < low) { max1 = Math.max(max1, sf[i]); } else { max2 = Math.max(max2, sf[i]); }
                }
                int need1 = bitsFor(max1);
                int need2 = bitsFor(max2);
                int best = -1;
                int bestCost = 1 << 30;
                for (int k = 0; k < 16; k++)
                {
                    if (SLEN1[k] < need1 || SLEN2[k] < need2) { continue; }
                    int cost = low * SLEN1[k] + (sf.length - low) * SLEN2[k];
                    if (cost < bestCost) { bestCost = cost; best = k; }
                }
                if (best < 0) { sf = null; }
                else { compress = best; }
            }
            if (x.sf != null && sf != null)
            {
                int s1 = SLEN1[compress];
                int s2 = SLEN2[compress];
                int low = x.longType() ? 11 : 18;
                int bits = 0;
                for (int i = 0; i < sf.length; i++)
                {
                    int len = i < low ? s1 : s2;
                    data.put(sf[i], len);
                    bits += len;
                }
                int rest = x.p23 - x.part2;
                data.copy(res, resBase, x.start + x.part2, rest);
                p23 = bits + rest;
                gain = Math.min(255, x.gain + gainSteps);
            }
            else
            {
                // Mixed blocks: keep every bit as it was.
                data.copy(res, resBase, x.start, x.p23);
                p23 = x.p23;
                gain = Math.min(255, x.gain + gainSteps);
            }
        }
        side.put(p23, 12);
        side.put(x.present ? x.bigValues : 0, 9);
        side.put(gain, 8);
        side.put(compress, 4);
        side.put(x.switching, 1);
        if (x.switching == 1)
        {
            side.put(x.blockType, 2);
            side.put(x.mixed, 1);
            side.put(x.table[0], 5);
            side.put(x.table[1], 5);
            for (int i = 0; i < 3; i++) { side.put(x.subblock[i], 3); }
        }
        else
        {
            for (int i = 0; i < 3; i++) { side.put(x.table[i], 5); }
            side.put(x.region0, 4);
            side.put(x.region1, 3);
        }
        side.put(x.preflag, 1);
        side.put(x.scale, 1);
        side.put(x.count1, 1);
    }
}
