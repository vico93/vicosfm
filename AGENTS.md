# Vico's FM

The product is a radio block with an FM dial. The client streams a station at
the block's position. Future slices will supply stations from datapacks, sync
radio state and let parrots dance near a playing radio. **No commands, even
for debugging. All player controls belong in the block UI.**

## Workflow

- Muse writes the brief, reviews the diff and handles commits with the user's
  approval. OpenCode executes one brief at a time. Keep prompts, briefs,
  documentation and reports in English.
- Leave changes uncommitted. Do not stage, commit, push, create remotes or
  repositories, publish, add CI or modify sibling projects. Build locally.
- Read the active brief, respect its scope and append a `## Report` to it.
  Run the Gradle wrapper's `build` task. Record evidence, dependency versions
  and licenses, assumptions, deviations, manual tests and any exact blocker.

## Guardrails

- Preserve the wizard's Minecraft 26.4.1, Fabric, Java 25 and split source
  setup. Verify APIs against the resolved sources. Keep screens, playback,
  HTTP and decoding client-side; common code must load on dedicated servers.
- Prefer the vanilla sound engine and the Records category. Never block the
  render thread on network or decoding. Bound buffers, tolerate underruns,
  report failures and release streams on retune, off, removal or world exit.
- No copyleft dependencies, including bundled natives and transitive decoders.
  Register only the HTTP source. Recheck the dependency tree before upgrades.
- Use the user's exported radio art. Keep `tmp/` ignored and read-only;
  edit only copies in the mod's assets. Brief 01 uses temporary stations. Defer datapacks,
  multiplayer sync, parrots, redstone, ICY, static, configuration, recipes
  and server-provided URLs until a brief explicitly scopes them in.
