# Version Capability Boundaries

DDS Tweak supports many Minecraft generations from one canonical source tree. A successful compile is not enough: each target JAR must contain only features that the target Minecraft version can actually implement.

## Rule

A feature with a hard Minecraft-version capability boundary must be registered in `config/version-capability-boundaries.json`.

For every target below the feature's minimum supported version:

1. **No configuration entry** — the config field and option must not be compiled into the target.
2. **No feature implementation classes** — the feature package must be excluded from that target's Java source set.
3. **No Mixin classes** — feature Mixins must be excluded from the target source set.
4. **No Mixin registration** — the processed `dds-tweak.mixins.json` must not reference the feature.
5. **No final-JAR residue** — the release JAR must not contain classes under the registered feature/Mixin prefixes.
6. **No empty compatibility stubs as a substitute** — an empty class that only makes an unsupported target compile does not count as a clean boundary.

For every target at or above the minimum supported version, the inverse is required: the registered config key, Java packages and Mixins must be present. This prevents a capability from silently disappearing on a version where it is supposed to work.

Shared canonical source files may contain ReplayMod preprocessor branches, but unsupported target projects must exclude the complete feature package before compilation. The boundary is therefore defined by the target artifact, not by whether a shared source file happens to exist in the repository.

## What is not a capability boundary

A feature that is valid on both old and new Minecraft versions but needs different hooks is an **implementation-generation split**, not an unavailable feature.

Example: Helpful Hitboxes uses different outline hooks before and after Minecraft 1.16. Both versions implement the feature, so the build should select exactly one implementation rather than remove the whole feature.

## Current hard boundaries

| Feature | Minimum Minecraft | Unsupported targets must omit |
| --- | --- | --- |
| `chatTooltipOcclusion` | 1.15.2 | config, feature package, Mixin package and Mixin registrations; 1.14.4 lacks the command-suggestion overlay used for occlusion |
| `cameraPlayerSelector` | 1.16.1 | Camera selector config keys, R hotkey registration, GUI entries and the complete `ddstweak/feature/cameraplayerselector/` implementation; the first active build target with support is 1.16.5 |
| `miniHudIndependentInventoryPreview` | 1.21.1 | Visual config, preview bridge and MiniHUD render Mixin; existing MiniHUD player-inventory adapter remains unchanged |
| `compactStatusEffects` | 1.21.1 | config, feature package, Mixin package and Mixin registrations; 1.21.1 and 1.21.2+ renderer generations are selected separately |
| `noCommandConfirm` | 1.21.6 | config, feature package, Mixin package and Mixin registration |
| `happyGhastRidingSpeed` | 1.21.6 | config, feature package, Mixin package and Mixin registrations |
| `disableEndFlash` | 1.21.9 | config, feature package, Mixin package and Mixin registrations |
| `betterSnowCoverage` | 1.21.11 | config and feature package; rendering uses Fabric model/renderer APIs instead of renderer-specific Mixins |
| `locatorHeads` | 1.21.8 | Locator feature and Mixin packages, four Mixin registrations and Visual config; earlier target JARs omit the entire client-only locator implementation |
| `blockSoundTracker` | 1.21.11 | Visual config, sound-tracker classes and event Mixin; unavailable on older targets |
| `netherPortalSideRendering` | 1.14.4 | Visual config, ModelBakery model extension and generation-specific internal-face culling; unsupported targets omit the setting and implementation |
| `endPortalSideRendering` | 1.14.4 | Visual config and End Portal block-entity Mixin, with renderer-specific side-height adapters; unsupported targets omit the setting and implementation |
| `shulkerRestock` | 1.14.4 | Tweaks config and restock client classes on every active version; server `autoRestock` authority remains in CDA |
| `tabFakePlayersLast` | 1.21.11 | Visual config, Tab grouping classes and Mixin; legacy Tab behavior remains unchanged |
| `redstoneInspector` | 1.21.11 | Visual options, inspect/rescan hotkeys, GUI/initialization and redstone inspection classes |
| `fakePlayerDistance` | 1.21.11 | Visual range options, editor/preview hotkeys, GUI and distance integration classes; compatible CDA required |
| `litematicaReplacePreserveState` | 1.21.11 | Tweaks config, state planner, runtime adapter and optional Litematica Mixins; all excluded on older targets |

Compact inventory status effects (1.21.1+) keep six 24×24 frames per column. Hovering an effect expands only that effect; later rows in its own column move down by 8 px, and only vertically intersecting rows in farther columns move outward (including the next row when the expanded 32 px height intersects it). Unrelated frames remain anchored on both sides of the inventory. If the available horizontal space cannot accommodate the expanded row and displaced frames, the compact layout remains visible; Tab still selects the full vanilla list. Mouse hit testing and JEI/REI/EMI exclusion bounds follow the same frame geometry. Manual regression: seven effects, hover the fourth (seventh stays anchored), then first (seventh moves); repeat on the left, with additional columns, narrow GUI widths, and Tab.

The Happy Ghast riding speed setting in Tweaks accepts 0.5–12.0 (default 1.0); the controlling rider can also hold Alt and scroll in steps of 0.1. The multiplier scales local riding input, not the server's flying-speed attribute or movement-validation limits. Actual speed and multiplayer acceptance depend on vanilla movement and server behavior.

The replacement adapter additionally requires a stable Litematica patch within the bounded API-reviewed range for each of 1.21.11, 26.1.2, 26.2 and 26.3; see the feature version table. The GUI and optional Mixin activation share that same gate. See [replacement documentation](features/litematica-state-replacement.md). Validated single-state pairs pass through the native replacement path; multi-state pairs use the enhanced local or native command task, including on Servux servers. The supported-version feedback hook filters exact vanilla no-match system messages within an owned command window and fails open on observed interference. Standard multiplayer fill generation now reduces exact state commands using bounded complete client observations of loaded command subregions, with full-plan fallback for incomplete observations. Client snapshots cannot guarantee server-side completeness. The optimized scan uses section palette checks only to reject missing states and reads the exact clipped coordinates for positive candidates; command arguments are cached per task. Standard enhanced multiplayer vanilla fill skips the native gamerule probe and does not modify server feedback settings; the original feedback preference is applied within the bounded client feedback window. Other routes retain native startup.

## Shulker Restock configuration (all active targets)

The DT client-side Shulker Restock preference is supported from 1.14.4 onward,
including all 21 current active build targets. Both whitelist and blacklist use
the existing shared `ITEM` multi-select picker on every target. Their
selection/commit path applies `RestockPreferencePolicy.valid` uniformly;
modern-only snow and block-sound pickers retain their separate 1.21.11 gate.

This is a client configuration/UI compatibility promise, **not** server authority:
actual restocking still requires the matching CDA rule, protocol capability and
server-side checks. A successful target build is not a substitute for testing
the picker, saved lists and the CDA handshake in Minecraft.

Camera navigation requires the CDA command-camera capability. CDA gates its Camera commands at Minecraft 1.16.1 (`MC >= 11601`); therefore DT removes the selector entirely on 1.14.4 and 1.15.2 rather than showing a UI that cannot pair with CDA. The Camera enabled option, player-name option, R hotkey, configuration rows, initialization and implementation package share this boundary. The artifact contract checks both persisted Tweaks config keys, the hotkey registration, the configuration-screen references, the initializer reference and the complete selector package in every final JAR.

## Adding a new version-limited feature

Before implementation:

1. Determine the first Minecraft version that exposes the required game mechanism/API.
2. Add one entry to `config/version-capability-boundaries.json`.
3. Gate the feature's config field/option with the same ReplayMod version condition.
4. Put implementation and Mixins under dedicated package prefixes listed by the contract.
5. Run `buildAndGather`.

`buildAndGather` is responsible for checking both sides of every registered boundary against the processed Mixin config and the final release JAR. A future feature such as a UI or render tweak that cannot exist on older targets must follow this contract instead of introducing no-op compatibility classes.


The portal side-rendering minimum is now 1.14.4. 1.14.4–1.16.5 use the legacy BlockElement/ModelBakery and End Portal renderer adapters; Nether Portal culling targets Block through 1.15.2 and BlockBehaviour from 1.16.0; 1.17.1–1.18.2 use the legacy ModelBakery return hook; 1.19.4 and 1.20.1 use ModelLoadingPlugin. All four 1.17.1–1.20.1 runtime targets have passed user testing. P2e's 1.14.4, 1.15.2 and 1.16.5 runtime checks also passed; CI run 45771407805 completed buildAndGather for all 21 activeVersions.

## MiniHUD beacon display boundaries (DT #242)

The minimum for `miniHudCdaBeaconRange` is 1.17.1. MiniHUD already has a native placed-beacon overlay and handheld preview in this generation, but the handheld entry point changes by generation: 1.17.1 draws from `OverlayRendererBeaconRange.renderBeaconBoxForPlayer`; 1.18.2–1.20.6 draws from `OverlayRenderer.renderBeaconBoxForPlayer`; 1.21.1+ uses the dedicated `OverlayRendererHandheldBeaconRange`. Package the legacy placed and handheld Mixins from 1.17.1 and the modern quads/outlines and handheld Mixins from 1.21.1, selecting the applicable target with the optional Mixin plugin. Do **not** exclude the entire existing `ddstweak/mixin/integration/minihud/` folder, which contains an unrelated legacy inventory preview Mixin. `miniHudFreeCameraBeaconFix` is a separate 1.18.2+ option: the legacy renderer anchors `renderBeaconBoxForPlayer` to the real player, while 1.21.1+ retains its dedicated renderer update hook. The 1.17.1 legacy geometry override uses the real player when CDA range is enabled.

The 1.14.4–1.16.5 DT versions are **explicitly excluded from this MiniHUD beacon display feature**, as confirmed by the user: historical MiniHUD has no matching beacon renderer and no fallback shall be developed. No feature config or Mixin should appear in those builds; all existing DT features must remain intact. Runtime tests remain mandatory for eligible versions.
