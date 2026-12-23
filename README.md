# Vico's FM

![The FM dial, tuned to 79.1 MHz](docs/screenshots/dial.png)

![Vico alongside a Radio block](docs/screenshots/2026-12-23_19.16.44.png)
![The wooden radio block, with a parrot dancing nearby](docs/screenshots/radio.png)

A Fabric radio block for Minecraft 26.4.1. Place a **Radio** from Creative →
Functional Blocks, right-click it, switch it on and scroll the FM dial. Audio
plays at the block and uses the Jukebox/Note Blocks volume slider. Close the
dial to keep listening. Turn the radio off to stop music and static.

![The Radio recipe](docs/screenshots/2026-12-23_19.17.11.png)

An axe mines the wooden radio faster than an empty hand. Parrots within
3.46 blocks of its center dance while you hear a station. Static and muted
audio don't trigger dancing. One playing radio in range is enough.

The default Radio Paradise stations are **90.0** (Mellow), **98.0** (Main)
and **106.0** (Rock). Each listener connects directly to the station. Live
Ogg FLAC uses more bandwidth than MP3 or AAC. Pausing a private world closes
the stream; resuming reconnects to the live broadcast.

## Station datapacks

Copy [the example pack](docs/brief-02-test-pack) into your world's
`datapacks` folder or enable it under **Data Packs** when creating a world.
Keep `pack.mcmeta` at the pack root (data format 129 for 26.4.1). Put your
stations in `data/<your_namespace>/vicosfm/stations.json`:

```json
{
  "replace": false,
  "stations": [
    {
      "name": "Radio Paradise · MP3",
      "frequency": 94.0,
      "url": "https://stream.radioparadise.com/mp3-192"
    }
  ]
}
```

The server reads all namespaces in pack order. With `replace` omitted or
`false`, entries append. `true` clears all earlier entries, including the
[built-in stations](src/main/resources/data/vicosfm/vicosfm/stations.json).
The last valid entry at each frequency wins; the log identifies duplicates
and invalid entries. Use 76.0–108.0 MHz in 0.1 MHz steps, a nonblank name
(up to 128 characters) and a direct HTTP(S) stream URL (up to 1,024 characters).
The [extended-band test pack](docs/brief-03-test-pack) adds Radio Paradise
MP3 at **79.1 MHz** for testing. The three built-in stations stay in place.

The dial updates on join and after a successful server datapack reload. In
singleplayer you can also save, quit and reopen the world to pick up edits.
Each player's tuning remains local in shared worlds. Players within 64 blocks
can see a track title when a listener's station provides ICY metadata.
Use trusted packs and servers: station URLs are sent to clients, and there
is no URL confirmation prompt. Avoid putting private credentials in URLs.

Supported streams: Ogg FLAC, MPEG-1 Layer III MP3 without CRC, and ADTS AAC
(including tested AAC+). Playlists, Ogg Vorbis/Opus, MPEG-2/2.5 MP3 and MP4
containers are unsupported. Static plays between stations, while buffering
and on errors. Retune or switch off and back on to retry.

## Development and playtesting

Use JDK 25 and the included Gradle wrapper. On Windows, run `./gradlew.bat build`
to build locally or `./gradlew.bat runClient` to playtest. The optional
`runClientGameTest` Gradle task checks the block material, server reloads
with an open dial, both dial limits and the 79.1 MHz lock. It saves screenshots
under `build/run/clientGameTest/screenshots` and keeps the radio off.
See [Brief 03](docs/brief-03-dial76-wood-parrots.md) for the wooden radio and
parrot playtest, [Brief 02](docs/brief-02-datapack-decoders-static.md) for
streaming checks and [the extra pack](docs/brief-02-extra-pack) for Express
and Arauto FM.

### License
[MIT](LICENSE)

----

*Made with virtual* 💓 *by [Muse.ai](https://ai.meta.com/muse/) and [GPT 6.3 Astra](https://openai.com/index/introducing-gpt-6-3-astra/)* 🤖🤖
