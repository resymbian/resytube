# Speaker sound

The phone cannot decode and process audio in Java in real time, so the MP3 is rewritten **without decoding it**:
every granule's scalefactors and global gain are changed and the Huffman data is copied bit for bit
(`src/rt/media/Mp3Filter.java`).

What it does, and why:

| Step | Reason |
|---|---|
| Lowest bands turned down (18/12/7/4/2 dB below ~770 Hz) | Phone speakers give almost nothing under 200-300 Hz; bass they cannot play only costs headroom and rattles the case. |
| Whole signal raised by what that freed | Louder where the speaker actually works. |
| Leveller: each granule's gain moves half-way back to the song's running average (+4 / -1 steps of 1.5 dB) | Small speakers sound clearer and stronger with little dynamic range. The encoder's global gain follows loudness, so it is a free level detector. Measured on a real stream: loudness range 8.3 LU to 5.3 LU. |

Not done: generating bass harmonics (the "missing fundamental" trick). It needs the spectrum values changed,
which means Huffman-decoding and re-encoding them with the full code tables; too heavy for a J2ME phone.

Background: Waves, LANDR, MasteringBOX and Wwise material on mixing for small speakers (checking with 200/400/800 Hz
high-pass, loudness targets, compression helping on small speakers); psychoacoustic bass enhancement patents (US 8625813, 9413316, 8005233).
