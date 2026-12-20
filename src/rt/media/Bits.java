package rt.media;

/** Bit-level reading and writing over byte arrays, most significant bit first. */
final class Bits
{
    private Bits() { }

    static int get(byte[] a, int base, long bitPos, int n)
    {
        int v = 0;
        for (int i = 0; i < n; i++)
        {
            long p = bitPos + i;
            int idx = (int) (p >> 3) - base;
            int bit = idx >= 0 && idx < a.length ? (a[idx] >> (7 - (int) (p & 7))) & 1 : 0;
            v = (v << 1) | bit;
        }
        return v;
    }

    /** Appends bits to a growing buffer. */
    static final class Writer
    {
        byte[] buf = new byte[1024];
        int bits;

        void put(int value, int n)
        {
            for (int i = n - 1; i >= 0; i--)
            {
                int byteAt = bits >> 3;
                if (byteAt >= buf.length)
                {
                    byte[] bigger = new byte[buf.length * 2];
                    System.arraycopy(buf, 0, bigger, 0, buf.length);
                    buf = bigger;
                }
                if (((value >> i) & 1) != 0) { buf[byteAt] |= (byte) (0x80 >> (bits & 7)); }
                bits++;
            }
        }

        /** Copy {@code n} bits from a source buffer. */
        void copy(byte[] src, int base, long fromBit, int n)
        {
            while (n > 0)
            {
                int chunk = n > 16 ? 16 : n;
                put(get(src, base, fromBit, chunk), chunk);
                fromBit += chunk;
                n -= chunk;
            }
        }

        int bytes() { return (bits + 7) >> 3; }
    }
}
