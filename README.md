<p align="center"><img src="res/logo.png" width="96" alt="ResyTube"></p>

# ResyTube

Music player for Symbian S60 / J2ME phones. Searches [S60Tube](https://s60tube.io.vn/) and plays the MP3 stream.

- Clean dark interface, keys only: search, favorites, now playing.
- **Speaker sound**: reshapes the MP3 for a phone speaker (turns the bass the speaker cannot play down, raises the rest) without decoding it, so it costs the phone almost nothing.
- Falls back to the original stream if a phone will not take the reshaped one.

## Install

Download `ResyTube-<version>.jar` and `.jad` from [Releases](../../releases), copy to the phone and open the `.jad`.

## Keys

| Key | Does |
|---|---|
| Up / Down | move, or volume in the player |
| Left / Right | previous / next song in the player |
| OK | open, play / pause |
| Right soft key | menu or main action |

## Build

JDK 8 and a shell:

```sh
./tools/bootstrap.sh   # downloads the CLDC/MIDP jars and ProGuard
./tools/test.sh
./tools/build.sh       # dist/ResyTube-<version>.jar/.jad
./tools/build.sh test  # adds a bundled song for trying the player offline
```

How the speaker sound works is described at the top of `src/rt/media/Mp3Filter.java`.
