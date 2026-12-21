# Brief 03 — Extended dial (76–108), wooden radio, dancing parrots

Project: **Vico's FM** (Fabric 26.4.1). Slices 01+02 are committed
(`4ddd36f`). Three queued items in one slice, in this order. **No
commands** — UI only, as always. Do not commit, push, or create remotes;
Muse reviews, the user playtests. `tmp/` originals are read-only and
gitignored: copy out, never edit in place. Do not edit the user's
gitignored OpenCode config/skills.

## Scope

### 1. Extended FM dial: 76.0–108.0 MHz

Brazil uses the extended FM band (eFM, down to 76.1) for migrated AM
stations — CBN Porto Alegre is 79.1, Rádio Metrópole 80.7, Rádio Fátima
87.9 in the user's station list.

- Dial range, needle travel, scale labels/ticks and station validation
  all move from 88.0–108.0 to **76.0–108.0**. Existing stations and
  saved frequencies keep working unchanged.
- Keep the approved dial look and scroll feel; the scale just gets
  longer. Station markers, snap/lock behavior and static between
  stations behave as before across the whole range.
- Update README/datapack docs that mention 88–108.

### 2. Wooden texture + jukebox material

- Replace the radio block texture with a copy of
  `tmp/an-80s-fm-radio-system-based-on-minecraft.png` (64x64, same atlas
  and model, no geometry/UV changes). Regenerate the mod icon from the
  new front face if it was derived from the old texture.
- Block properties match the vanilla **jukebox**: wood sound type,
  hardness 2.0, blast resistance 6.0, bass note-block instrument, dirt
  map color. Prefer copying the vanilla block's properties
  (`ofFullCopy`-style) if 26.4.1 offers it; report the route used.
- Ensure the block is in the axe-mineable tag (datagen or data file,
  whichever the project uses).
- Verify, do not assume: furnace-fuel and flammability behavior of the
  vanilla jukebox in 26.4.1 and what the copy brings along. Report the
  outcome; add neither beyond what the copy gives.

### 3. Parrots dance near a playing radio

The user's requirement since planning: parrots near the radio dance
while the stream is playing, like vanilla jukebox parrots.

- Client-side: while a radio is audibly playing (stream locked, not
  static, not off, within audible range), nearby parrots dance; they
  stop when playback stops, the station is lost to static, the radio is
  broken, or they leave range.
- Reimplement the pattern, do not copy code from other mods (the
  CC:Wicked `dj` parrot dance is MPL-2.0; this mod is MIT). Investigate
  the vanilla mechanism in 26.4.1 first (how jukebox playback makes
  parrots dance — e.g. `setRecordPlayingNearby`-style state renewed
  while a source is in range) and report what was used.
- Radius consistent with audibility, capped sensibly for parrots
  (vanilla jukebox parrot range is the reference; state the value).
- Multiple radios: any playing radio in range keeps the dance going;
  no flicker when crossing between two.

### Out

- HLS/m3u8 playback (future slice), multiplayer radio-state sync,
  redstone, trust policy, speakers/portable variants, crafting recipe,
  commands of any kind, commits/pushes/remotes/CI.

## Acceptance

- `gradlew clean build` green; existing GameTests still pass.
- Playtest script covering: dial sweeps 76–108 with markers at the low
  end (test datapack station below 88, e.g. 79.1, validates and tunes);
  new wooden texture on block/item/icon, wood sounds, axe faster than
  hand; parrot placed near a playing radio dances, stops on power-off,
  static, break and out-of-range.
- Report appended to this brief: files changed, property-copy route,
  fuel/flammability outcome, parrot mechanism and radius, every
  deviation. Stop only when acceptance passes or on a genuine blocker
  named exactly.

## Report

**2026-12-21 — Clean build and client GameTests passed.** The distributable
is `build/libs/vicosfm-1.0.0.jar` (2,420,302 bytes). A separate powered
client test reached the live 79.1 MHz station, checked the vanilla parrot
pose and verified that the dance stopped and resumed during an audio stall.

### Dial and station data

- `RadioBlockEntity.java` now starts new radios at **76.0 MHz**. Its shared
  bounds drive saving, loading, tuning, server validation, the needle and
  the catalog capacity. `Station.java` and `StationCatalog.java` update the
  validation messages. The `Frequency` integer still stores tenths of a MHz.
  A save/load check preserved power and 76.0, 79.1, 88.0, 90.0, 98.0, 106.0
  and 108.0. A test reload accepted 79.1 and 80.7 and rejected 75.9, 108.1
  and 76.01 with indexed errors.
- `RadioScreen.java` retains the 220-pixel scale, half-MHz ticks, original
  colors, needle animation, 0.3 MHz nominal wheel step and ±0.2 MHz capture.
  Labels every 4 MHz leave room for three digits. The built-in stations are
  unchanged. [README](../README.md) documents the range and the opt-in
  [test pack](brief-03-test-pack) (`pack.mcmeta` and
  `data/efm/vicosfm/stations.json`). The pack assigns Radio Paradise MP3 to
  79.1 for testing; the frequency is a virtual preset.
- `StationCatalogPayload.java` and `VicoSFM.java` use Fabric's bounded
  `registerLarge` for the existing clientbound catalog. The wider band can
  hold 321 stations. A full catalog with long UTF-8 names and URLs reached
  the integrated client and round-tripped through the codec in **1,100,390
  bytes**, above the 1 MiB split threshold. The upper bound of 1,114,196
  bytes includes the count, frequencies, length prefixes and text limits.
  No radio-state broadcast or change to the tuning protocol was added.

### Wood, tools, fuel and fire

- `src/main/resources/assets/vicosfm/textures/block/radio.png` is a byte-for-byte
  copy of `tmp/an-80s-fm-radio-system-based-on-minecraft.png`, including in
  the jar. All eight original files in `tmp/` retained their SHA-256 hashes.
  The existing `assets/vicosfm/icon.png` matched the old north face. The new
  128×128 icon uses the same nearest-neighbor enlargement of the 16×16 crop
  at (16, 24); the pixel comparison found zero differences. The block and
  item still share the original model, UVs and transforms.
- **SOURCE-VERIFIED (26.4.1):** `VicoSFM.java` uses
  `BlockBehaviour.Properties.ofFullCopy(Blocks.JUKEBOX)` followed by the
  radio's own `setId`. `Blocks` and `BlockBehaviour.Properties` confirm
  wood sounds, 2.0 hardness, 6.0 blast resistance, bass and dirt map color.
  `src/main/resources/data/minecraft/tags/block/mineable/axe.json` appends
  the radio without replacing vanilla entries. The GameTest checked both
  blocks' tag membership and properties. Measured tool speeds on the radio:
  empty hand **1.0**, iron axe **6.0**.
- **Fuel:** `Items.JUKEBOX` separately attaches `COOKING_FUEL` using
  `COOKING_TIME_WOOD_BLOCKS` (300 ticks in a normal furnace).
  `AbstractFurnaceBlockEntity` reads the item component. The test confirmed
  it on the jukebox and absent on the radio. The radio cannot fuel a furnace.
- **Fire:** both blocks inherit or declare `ignitedByLava`, which `LavaFluid`
  checks when trying to start a nearby fire. Ordinary fire spread uses
  `FireBlock`'s own tables. Fabric's `FlammableBlockRegistry` returned
  **0 ignite / 0 burn** for each block. No fuel or fire registration was added.

### Client parrot behavior

- **SOURCE-VERIFIED (26.4.1):** `LevelEventHandler.notifyNearbyEntities`
  searches the block box inflated by 3 and calls `setRecordPlayingNearby`.
  `Parrot.aiStep` clears the flag if the source is outside **3.46 blocks**
  of the center or the source block is not a jukebox. `ParrotModel.getPose`
  reads `isPartyParrot()` to select `PARTY`.
- `RadioPlayback.java` uses the existing `END_CLIENT_TICK` after entity AI
  and before render extraction. Only a locked, active stream within the
  listener's 64-block range and with positive combined Master and Records
  volume renews the flag. A cached vanilla-size box limits the search to
  nearby parrots; the exact test is distance **< 3.46** from block center.
  Radios only set a positive flag for a bird that is not already dancing.
  This preserves a real jukebox source and allows any overlapping radio to
  renew the dance. When all sources stop, vanilla clears it on the next
  entity tick. No mixin, retained bird list, copied mod code or packet needed.
- **Measured:** the powered test inspected both `isPartyParrot()` and the
  model pose. A bird danced at 3.45 blocks, stopped at 3.47 and resumed on
  re-entry. It danced on all 41 successive positions across two playing
  radios four blocks apart. Turning one off kept it dancing; removing the
  last stopped both birds. A jukebox-sourced dance survived radio power-off.
  Settling, gaps, an HTTP 404, either muted slider and a listener 65 blocks
  away all suppressed the dance. A deliberately starved MP3 stream fell
  back to static after 57 ticks; the dance resumed on the same HTTP connection
  when audio returned. The test pack's live MP3 reached `PARTY` in 28 client
  ticks in the final powered run.

### Build, verification and limitations

- Windows wrapper with Gradle 9.9.4, Java 25.0.4.1, Minecraft 26.4.1, Loom
  1.20.2, Loader 0.20.1 and Fabric API 0.170.0+26.4.1. The external mappings
  index stopped at 26.3; the resolved Loom sources, vanilla data and Fabric
  source jars were used for exact behavior.
- `./gradlew.bat clean build --console=plain`: **BUILD SUCCESSFUL in 4s**,
  eight tasks executed. Ordinary `test` has no sources.
- `./gradlew.bat runClientGameTest --console=plain`: **BUILD SUCCESSFUL in
  31s**. `build.gradle` includes the extra station JSON only in test resources.
  `RadioGameTest.java` retains the ICY, static, join, append, replace and
  disconnect assertions. Reaching 98.0 from the new start takes 73 wheel
  steps instead of 33. Added material, endpoint and 79.1 lock checks. Reviewed
  `0000_appended.png`, `0001_replaced.png` and `0002_extended.png` under
  `build/run/clientGameTest/screenshots/`. Counts went 3 → 6 → 3 → 4.
- A separate temporary Fabric client test outside the project used a disposable
  integrated world, a loopback MP3 server, the test pack and OpenAL Soft's
  no-output driver. **BUILD SUCCESSFUL in 47s**. The wooden block, hotbar
  item and parrot were visible in the capture. The normal clean build and
  GameTest run followed it. Existing anisotropic-filtering and offline Realms
  log messages did not affect the tests. IDEA reported no Java errors;
  `git diff --check` passed with Windows line-ending notices.
- Runtime dependency and jar inspection found the same seven nested libraries:
  Lavaplayer and lava-common 2.2.7, HttpClient 4.5.14, HttpCore 4.4.16,
  Commons Logging 1.4.0 and JAAD 0.9.4 (Apache-2.0), JavaMP3 1.0.1 (MIT).
  No added dependencies, native decoders, test classes or test packs in the jar.
- **Scope and assumptions:** no scope deviations or blockers. The label
  spacing, test preset and catalog size bound are implementation choices.
  The automated run checked stream state, poses and tool speeds. Listening,
  wheel feel and manual mining remain for playtesting. No second client was
  connected. No gameplay commands, HLS, multiplayer radio-state sync, redstone,
  recipe, configuration or CI changes. OpenCode files and source art remained
  untouched. Changes are unstaged and uncommitted; no push or remote creation.

### Playtest script

1. Use **runClient** with JDK 25. Create a private Creative world and enable
   `docs/brief-03-test-pack` under **Data Packs**. Raise Master, Blocks and
   Jukebox/Note Blocks. Check the wooden icon at `assets/vicosfm/icon.png`
   in the jar, the Radio item in Functional Blocks and its placed front face.
   Listen for wood on placement and breaking.
2. Right-click a new radio. Switch on at 76.0 and sweep to 108.0 and back.
   Expect static between stations, a marker and lock at 79.1, and the original
   90.0, 98.0 and 106.0 markers. Save and reopen at 79.1 to check persistence.
3. Once music plays, close the dial and spawn a parrot one or two blocks away.
   Lead it four blocks away and back. Check that it stops and restarts.
   Repeat with a tuning gap, power-off and breaking the only playing radio.
4. Place two playing radios four blocks apart. Lead the parrot through the
   overlap. Switch off one while the bird is between them, then break the
   other. Only losing the last audible source should end the dance.
5. In Survival with two preplaced radios, compare an empty hand and an iron
   axe. The axe should be faster. Creative breaks both instantly; the client
   GameTest also checks the speed difference without a game-mode change.
