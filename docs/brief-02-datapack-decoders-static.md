# Brief 02 — Datapack stations, MP3/AAC, static, pause behavior

Project: **Vico's FM** (Fabric 26.4.1). Slice 01 is playtest-approved by
the user ("EXCELENTE", UI especially). This slice makes the radio real:
stations come from datapacks, common stream formats play, tuning between
stations sounds like a radio, and pausing does not leave the stream
behind. **No commands** — everything through the block UI, as always.

Working language: English. Do not commit, push, or create remotes; Muse
reviews, the user playtests, then commit happens.

## Scope

### In

1. **Datapack station catalog.** Stations are defined in datapack JSON at
   `data/<namespace>/vicosfm/stations.json` (any namespace, merged across
   datapacks in load order):
   ```json
   {
     "replace": false,
     "stations": [
       { "name": "Example FM", "frequency": 101.7, "url": "https://example.com/stream.mp3" }
     ]
   }
   ```
   - `replace: true` discards everything accumulated so far (including
     the built-in defaults), exactly like vanilla tag `replace`
     semantics. `false`/absent appends.
   - The three Radio Paradise stations from slice 01 become the built-in
     defaults, shipped as the mod's own datapack data — no hardcoded
     station list in code anymore.
   - Validation with clear log errors, never a crash: frequency within
     88.0–108.0, non-empty name, http/https URL only. Duplicate
     frequencies: later entry wins, log a warning.
   - The server owns the catalog and syncs it to clients on join and on
     datapack reload (`/reload`); the dial updates live. If the tuned
     station disappears in a reload, fall back to static/off state
     gracefully. Document the format in the README with an example.
   - Trust policy for server-supplied URLs is **not** this slice (still
     an open design decision), but do not make it worse: no new URL
     sources beyond the datapack catalog.
2. **MP3 and AAC playback.** Slice 01 only decodes Ogg FLAC (Lavaplayer
   Java decoder, natives excluded). Most real stations are MP3/AAC.
   Prior art (OpenFM) embeds pure-Java decoders as nested jars:
   JLayer 1.0.1 (MP3, LGPL-2.1) and JAAD (AAC). **Preferred MP3 decoder is JavaMP3** (`fr.delthas:javamp3:1.0.1`, MIT, pure Java, nested-jar precedent in other mods) so the mod ships zero copyleft; note it decodes MPEG-1 Layer I/II/III only, so MPEG-2/2.5 low-sample-rate MP3 streams will land in the static/error state — acceptable for this slice, log it clearly. Use JLayer only if JavaMP3 fails the acceptance stations, and report that switch explicitly.
   **JAAD license verified by Muse on 2026-12-21 — no need to stop:**
   the original JAAD project (jaadec.sourceforge.net) states "The
   library is released open-source as public domain", and the
   `com.tianscar.javasound:jaad:0.9.4` artifact on Maven Central
   declares Apache-2.0 in its POM (checked directly; jar is 642,689
   bytes, pure Java, no native binaries, no bundled license file —
   package the Apache-2.0 text + public-domain origin note ourselves).
   The LGPL-3.0+ listings in some indexes belong to a different
   project (aacdecoder-android), not JAAD. JLayer's LGPL-2.1 is the
   only copyleft piece in this slice.
   - Add MP3 (JavaMP3, MIT) and AAC (JAAD) as
     nested jars via Loom `include`, unmodified, with their license
     texts and notices packaged in the mod jar (e.g. under
     `META-INF/licenses/`), and update `META-INF/vicosfm-libraries.txt`.
     The mod's own code stays MIT; LGPL constrains the library itself,
     and nested-jar packaging keeps it replaceable.
   - Keep the existing Ogg FLAC path working. Ogg Vorbis/Opus and
     M3U/PLS playlists are welcome only if they fall out cheaply;
     otherwise list them as not supported in the report.
   - Format detection from the stream itself (content type / magic
     bytes), not from the URL extension. Unsupported or broken streams
     land in the static/error state, never a crash.
   - Prove it with at least one real MP3 station and one real AAC
     station added through a test datapack, not hardcoded. Verified
     live by Muse on 2026-12-21 (HTTP 200): MP3
     `https://stream.radioparadise.com/mp3-192` (`audio/mpeg`) and AAC
     `https://stream.radioparadise.com/aac-320` (`audio/aac`) — same
     station family as the slice 01 defaults, so no new trust surface.
     If either is down at run time, find a stable replacement and
     record it in the report.
3. **Static noise.** While the radio is on and the needle is between
   stations, buffering, or the tuned station failed, play generated
   static (client-side generated PCM through the same positional sound
   path, Records category, same attenuation) instead of silence.
   Crossfade static↔station briefly on lock/unlock; no static when the
   radio is off. Volume conservative — it should sell the analog dial,
   not hurt. No audio asset files; generate the noise.
4. **ICY track metadata, jukebox-style.** When the stream carries ICY
   metadata (`Icy-MetaData: 1` request, `StreamTitle` blocks), the
   listening client parses artist/title and reports it; players near
   the radio see it the same way vanilla shows a jukebox disc starting:
   the "now playing" overlay above the hotbar, on track change only,
   never spammed per metadata block. Design constraints:
   - Metadata is client-reported, so treat it as untrusted: server
     relays only for a radio that player is actually near and tuned to,
     sanitizes (strip control/formatting codes, cap length), dedupes
     identical titles, and rate-limits updates per radio.
   - Range matches audibility (the 64-block attenuation radius is the
     ceiling; use the same radius logic as the sound).
   - No metadata in the stream, or a station that never sends it:
     nothing shown, no error. Retuning/power-off clears nothing
     visually beyond not sending further updates.
   - Prove it with a station that sends ICY titles (record which one in
     the report) and note the exact overlay mechanism used in 26.4.1.
5. **Pause behavior.** Investigate how the 26.4.1 client sound engine
   treats our stream when the game pauses (singleplayer integrated
   server stops; the stream thread currently keeps downloading, so on
   resume playback is behind live). Preferred outcome, if clean:
   the radio keeps playing during pause, like a real radio. If that
   fights the engine, the accepted fallback: on resume, drop the
   buffered audio and reconnect so playback is live again, not delayed.
   Document which route was taken and why, with the classes checked.
   Acceptance: pause for 60 seconds with a station playing; on resume
   it is either still live (kept playing) or reconnects to live within
   a few seconds — never minutes behind.

### Out

- Parrots dancing (next slice), multiplayer state sync of the radio
  itself (catalog sync in item 1 is in; who tuned what is not),
  redstone, trust policy/URL confirmation,
  CC:Tweaked peripheral, speakers/portable variants, crafting recipe,
  final art changes, commands of any kind.
- Any change to `tmp/` originals. Commits, pushes, remotes, CI.

## Acceptance

- `gradlew clean build` green; jar size and nested-library list in the
  report, with every added library's version and license.
- Playtest script for the user covering: default stations still tune;
  a test datapack adds an MP3 and an AAC station; `replace: true`
  removes the defaults; `/reload` updates the dial live; static between
  stations and on a broken URL; ICY now-playing overlay on track
  change; 60-second pause behavior; dial feel and
  audibility remain user-verified.
- Report appended to this brief; every deviation and assumption listed.
   Stop only when acceptance passes or on a genuine blocker named exactly.

## Report

**2026-12-21 — Build and automated checks passed.** The distributable is
`build/libs/vicosfm-1.0.0.jar`, **2,418,107 bytes (2.3061 MiB)**. The private
world test paused for **60.022 s** and received fresh PCM on a new channel
**1.103 s after resume**. Both additional stations supplied by the user
played through the dial and delivered ICY titles. Audibility, relative
levels, directional attenuation and dial feel still need a listening test.

### Catalog and dial

- **SOURCE-VERIFIED:** Minecraft 26.4.1 `MultiPackResourceManager` and
  `FallbackResourceManager` return resource stacks grouped by identifier.
  `StationCatalog` selects the exact path `vicosfm/stations.json`, retains
  vanilla resource filtering, and orders entries across namespaces by
  `listPacks()` priority, then by identifier within one pack. Each valid
  `replace: true` clears the accumulated map. Entries are sorted by frequency
  for delivery. The three original URLs now live only in the built-in data.
- Fabric `SERVER_STARTED` reads the active server resources. `JOIN` sends
  the current catalog; `END_DATA_PACK_RELOAD` publishes and resends only on
  success. The registered clientbound codec caps the list at 201 positions,
  names at 128 characters and URLs at 1,024. The client validates its copy,
  refreshes the open readout and markers, and forgets the list on disconnect.
  The stored dial value survives removal of a station. An on-air radio falls
  back to static at that frequency. The existing screen, needle animation,
  wheel speed and ±0.2 MHz capture are retained. Overlapping capture windows
  choose the closest station; long names are clipped to the scale width.
- **Measured:** an integrated world joined with three stations. Loading the
  `aircheck` pack raised the count to six; switching it to replace left
  three test entries. The same open screen changed from Main Mix to No
  station at 98.0. An empty name, a file URL and 109 MHz each produced an
  indexed error. A later 98.0 entry won with a warning. A malformed
  `stations` array with `replace: true` left the built-ins intact. Breaking
  the block disposed its sound. The disconnect check saw an empty catalog.
- The [README](../README.md) documents the format and limitations. The
  [main test pack](brief-02-test-pack) and [extra pack](brief-02-extra-pack)
  are opt-in examples outside the distributable. Data format 129 comes from
  `SharedConstants.DATA_PACK_FORMAT_MAJOR` (minor 0).

### Streaming, noise and pause

- **SOURCE-VERIFIED:** one cancellable Apache HttpClient GET per connection
  requests `Icy-MetaData: 1`, with 8 s connect and 10 s read timeouts.
  HTTP(S) is the sole source. The same response supplies detection bytes,
  metadata and audio. The virtual worker checks magic and MIME type, strips
  ICY, decodes and downmixes. The URL suffix has no role. Closing interrupts
  the worker and aborts HTTP off the client thread. A failed connection
  leaves the radio on static with a dial hint, local message and log entry.
- Kept Lavaplayer's Java Ogg FLAC decoder, using `OggPacketInputStream`,
  `FlacMetadataReader` and `FlacFrameReader` directly. This replaces the
  high-level player/source registration so the client can process ICY on the
  very same stream. No additional media source managers are registered.
  JAAD uses `ADTSDemultiplexer`, `Decoder.create` and little-endian
  `SampleBuffer` frames. JavaMP3 uses `Sound`.
- The first live MP3 join failed at `Decoder.samples_III`: the frame wanted
  499 bytes from before the connection opened. `primeMp3` now reads Layer III
  frame boundaries with Lavaplayer's Java `Mp3FrameReader`, silences only
  the initial undecodable frames' side information and retains their main
  data to fill the 511-byte bit reservoir. Both MP3 endpoints then passed.
  No decoder classes were patched. No JLayer or native decoder was needed.
- All paths yield 44.1 kHz signed 16-bit mono. Other rates use linear
  interpolation. Each worker can queue twelve 100 ms blocks. The sound
  thread polls without waiting and starts after five blocks. It reserves a
  block for a 100 ms linear crossfade on unlock, failure or underrun and
  fades back in on lock. Noise is generated in memory (peak ±720 / 32,768).
  `RadioSound` stays on `SoundSource.RECORDS` at the block center with the
  same volume 4 and linear 64-block attenuation. Static uses that channel
  throughout. Off, range exit, removal, unload and disconnect close it.
- **Pause decision:** `Minecraft` calls `SoundManager.pauseAllExcept` for
  MUSIC and UI in a paused private world. `SoundEngine.pauseAllExcept`
  pauses Records via `Channel.pause`; `Gui.setScreen(null)` resumes sound.
  `Channel.attachBufferStream` queues four buffers. To avoid playing those
  stale buffers or changing vanilla pause rules, the client tick closes
  the channel and worker on pause. After resume the normal four-tick tuning
  delay precedes a new GET. The measured 60-second check used 102.0 AAC,
  a real `PauseScreen`, wall-clock time and a new sound instance. The timing
  measures PCM reaching the channel; device latency is additional.

### ICY and validation

- `IcyInputStream` reads the interval's audio bytes, one length byte and
  up to 4,080 metadata bytes. It extracts `StreamTitle`, preferring UTF-8
  with a Latin-1 fallback. The client tick reports changes only for a
  playing source and coalesces fast changes. No title produces no overlay.
- The server checks spectator status, distance from the block center, a
  loaded radio, catalog membership, power and matching frequency. Private
  worlds use the saved radio. Shared worlds keep a transient per-player
  selection on that radio solely to validate reports. It is recorded only
  after the existing reach and interaction checks. It is never saved or
  sent to other players. The server cannot verify a client's audio content.
- The server independently strips formatting, controls and invisible format
  characters, normalizes spaces, caps the title at 160 UTF-16 units without
  splitting a surrogate pair, discards duplicate titles and limits a radio
  to one change per 100 game ticks. Only compatible clients in the same
  level within 64 blocks receive it. The client checks range again and
  calls `Minecraft.gui.hud.setNowPlaying(Component.literal(title))`, matching
  `LevelEventHandler.playJukeboxSong`. `Hud` supplies `record.nowPlaying`,
  the animated 60-tick overlay and narration. Retuning does not clear the HUD.
- **Measured:** the integrated client HUD contained **Now Playing: David
  Byrne - Like Humans Do** from `https://stream.radioparadise.com/mp3-192`.
  A repeat, a rapid different title and a mistuned report were suppressed.
  A subsequent synthetic title containing formatting, control and bidi
  characters displayed as `Track B`. An in-memory test also covered an empty
  metadata block, accented UTF-8, apostrophes and mixed single/bulk reads.

### Live and packaged evidence

An external Gradle probe used the final jar, its extracted nested jars and
Minecraft's remaining runtime libraries. It loaded URLs from the three JSON
catalogs. All seven live streams returned **65 consecutive 100 ms music
buffers each** with no post-lock underruns in those samples. Startup times
vary with network, station and JVM warmup. Peak is the maximum absolute
sample, including the fade-in. These measurements do not establish perceived
sound quality.

| MHz | Station / pack | Format | First PCM | Peak |
| ---: | --- | --- | ---: | ---: |
| 90.0 | Radio Paradise Mellow / built-in | Ogg FLAC | 2,228 ms | 13,832 |
| 92.0 | Express / extra | MP3 | 703 ms | 27,561 |
| 94.0 | Radio Paradise / test | MP3 | 705 ms | 30,049 |
| 95.7 | Arauto FM / extra | AAC+ | 300 ms | 32,768 |
| 98.0 | Radio Paradise Main / built-in | Ogg FLAC | 2,226 ms | 19,415 |
| 102.0 | Radio Paradise / test | AAC | 704 ms | 19,092 |
| 106.0 | Radio Paradise Rock / built-in | Ogg FLAC | 2,228 ms | 15,963 |

- Radio Paradise `mp3-192` and `aac-320` both returned **Megafaun - Real
  Slow**. The user-supplied Express URL returned `audio/mpeg`; Arauto
  returned `audio/aacp` at 64 kbps. Both declared `icy-metaint: 16000`.
  In-game titles included **DJ BOBO - LOVE IS ALL AROUND** and **ANA CASTELA
  COM PÉRICLES - SIMPLESMENTE ACONTECE (C)**. Both additional URLs are in
  [the extra catalog](brief-02-extra-pack/data/localcheck/vicosfm/stations.json).
- Each disconnect produced a fade, static with peak 720, then zero on close.
  The test pack's 108.0 endpoint returned HTTP 404, with the error and
  static channel present in-game. Loopback tests covered unsupported and
  truncated data, explicit rejection of MPEG-2/2.5, cancellation of a
  stalled socket, and injected ICY `Track A` → `Track B` in an Ogg FLAC
  stream served as `application/octet-stream` under a `.m3u` path.

### Build, dependencies and licenses

IDEA MCP file inspections and `build_project` found no compile errors. The
following wrapper runs used IDEA's terminal, with Minecraft 26.4.1, Java 25,
Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1 and Loom 1.20.2:

- `./gradlew.bat clean build --console=plain`: **BUILD SUCCESSFUL in 3s**,
  all eight tasks executed. Gradle's ordinary `test` has no test sources.
- `./gradlew.bat runClientGameTest --console=plain`: **BUILD SUCCESSFUL in
  28s**. The included opt-in Fabric client test uses a disposable integrated
  world, keeps power off, calls `MinecraftServer.reloadResources` twice and
  checks ICY boundaries, static, join, append, replace and disconnect. The
  two screenshots were inspected. This task is separate from `build`.
- A temporary external Fabric client test run through the wrapper's
  `runClient` exercised powered audio, server reports, HUD and the timed
  pause with OpenAL Soft's no-output driver. The full run passed in 1m 54s.
  Live and loopback probes were kept outside the project. The client test
  environment logged an unrelated anisotropic-filtering option error and
  offline Realms authorization messages. No second player was connected.
- `./gradlew.bat runServer --args="--initSettings" --console=plain` passed
  in 12s. Dedicated initialization only; `eula=false` was preserved.
- `./gradlew.bat dependencies --configuration clientRuntimeClasspath` and
  jar inspection confirmed seven non-transitive nested libraries. No native
  binaries, test classes, test packs, Rhino or copyleft decoder were packaged.
  `git diff --check` passed with Windows line-ending notices.

| Nested dependency | License | Nested bytes | Compressed bytes |
| --- | --- | ---: | ---: |
| `dev.arbjerg:lavaplayer:2.2.7` | Apache-2.0 | 734,680 | 640,511 |
| `dev.arbjerg:lava-common:2.2.7` | Apache-2.0 | 26,394 | 22,062 |
| `org.apache.httpcomponents:httpclient:4.5.14` | Apache-2.0 | 785,883 | 717,625 |
| `org.apache.httpcomponents:httpcore:4.4.16` | Apache-2.0 | 328,133 | 293,561 |
| `commons-logging:commons-logging:1.4.0` | Apache-2.0 | 76,064 | 70,000 |
| `fr.delthas:javamp3:1.0.1` (new) | MIT | 38,890 | 37,270 |
| `com.tianscar.javasound:jaad:0.9.4` (new) | Apache-2.0 | 648,608 | 567,221 |

Loom adds Fabric metadata. All 5 JavaMP3 and 319 JAAD class entries matched
the upstream sizes and CRCs. The mod remains MIT. The jar contains
`META-INF/licenses/JavaMP3-MIT.txt`, `META-INF/licenses/JAAD-Apache-2.0.txt`
and `META-INF/vicosfm-libraries.txt` with attribution and JAAD's public-domain
origin. References: [JavaMP3 POM](https://repo.maven.apache.org/maven2/fr/delthas/javamp3/1.0.1/javamp3-1.0.1.pom),
[MIT text](https://github.com/delthas/JavaMP3/blob/master/LICENSE),
[JAAD POM](https://repo.maven.apache.org/maven2/com/tianscar/javasound/jaad/0.9.4/jaad-0.9.4.pom),
[Apache-2.0 text](https://www.apache.org/licenses/LICENSE-2.0.txt).
Minecraft supplies Commons IO 2.22.0 and Commons Codec 1.23.0 (Apache-2.0),
and SLF4J API 2.0.20 (MIT). The test uses the existing Fabric API client
gametest module 6.0.27+d014d2f6ed (Apache-2.0); no added test dependency.

### Assumptions, limitations and deviations

- Frequencies use the existing 0.1 MHz storage steps. Over-precise values
  are rejected. Pack order, text limits, five-second ICY interval, 100 ms
  fades and the extra pack's virtual frequencies are implementation choices.
  A first nonblank title counts as a change; repeated metadata stays quiet.
- Direct audio streams only. MPEG-2/2.5 MP3, CRC-protected MP3, MP4-wrapped
  AAC, Vorbis, Opus and M3U/PLS are unsupported. The tested AAC+ stream
  reached full scale. Other stations, profiles and changing broadcasts may
  differ. Streams connect directly; URL trust policy remains deferred.
- Keeping Records playing during a true vanilla pause would require overriding
  the engine's rules. Used the accepted reconnect fallback. A long reload can
  also exhaust vanilla's queued audio: the first test expected the same
  channel throughout, observed it close, then verified automatic recovery
  on a replacement channel. An unchanged catalog entry alone does not
  trigger a reconnect. No guarantee of gapless audio during a stalled tick.
- No gameplay commands were added or run. The repeatable test exercises the
  server's reload API directly. Client resource-pack refresh is independent.
  No multiplayer radio-state broadcast, parrot, redstone, recipe, config,
  art or publishing changes. No staging, commits, remotes or edits to `tmp/`.
- **Test environment:** the first temporary game test used the development
  `run/` directory despite a working-directory override. Its newly created
  `Novo mundo` test save was moved to the external temporary test folder.
  The existing `teste` save was not opened. Minecraft rewrote ignored
  `run/options.txt`; Music was observed at 0%, Records at 100% and chunk
  fade at 0. Prior settings were unavailable, so no values were guessed.
  Subsequent external runs used a separate game directory. The included
  test runs under `build/run/clientGameTest`.

### Playtest script

1. In IDEA, run Gradle **runClient** with JDK 25. Create a private Creative
   world with the [test pack](brief-02-test-pack) enabled via **Data Packs**.
   Optionally add the [extra pack](brief-02-extra-pack). Set Master and
   Jukebox/Note Blocks above zero. Place **Radio** from Functional Blocks.
2. Right-click and switch on. Check gentle static at 88.0. Slowly scroll to
   Mellow 90.0, Main 98.0 and Rock 106.0. Check snap and fades both ways.
3. Check MP3 94.0 and AAC 102.0. With the extra pack, check Express 92.0 and
   Arauto 95.7. Close the dial and wait for a track change. Expect a short
   jukebox-style title above the hotbar, with no repeated identical updates.
4. Check static between stations and on the 108.0 failure. Retune to 102.0,
   close the dial, pause with Escape for 60 seconds and resume. Listen for a
   short reconnect and current audio. Check direction and fading past 64
   blocks, return, switch off in a gap and break a playing radio.
5. Run Gradle **runClientGameTest**. Compare `0000_appended.png` and
   `0001_replaced.png` in `build/run/clientGameTest/screenshots`. Expect six
   markers and Main Mix, then three markers and No station. The same dial
   stays open at 98.0 across both server reloads.
