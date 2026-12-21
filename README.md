# Vico's FM

A Fabric radio block for Minecraft 26.4.1. Place a **Radio** from Creative →
Functional Blocks, right-click it, switch it on and scroll the FM dial. Audio
plays at the block and uses the Jukebox/Note Blocks volume slider. Close the
dial to keep listening. Turn the radio off to stop music and static.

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
and invalid entries. Use 88.0–108.0 MHz in 0.1 MHz steps, a nonblank name
(up to 128 characters) and a direct HTTP(S) stream URL (up to 1,024 characters).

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
`runClientGameTest` Gradle task checks server reloads with an open dial and
saves before/after screenshots under `build/run/clientGameTest/screenshots`.
See [Brief 02](docs/brief-02-datapack-decoders-static.md) for the test plan
and [the extra pack](docs/brief-02-extra-pack) for Express and Arauto FM.

[MIT](LICENSE) · Vinícius Pontin
