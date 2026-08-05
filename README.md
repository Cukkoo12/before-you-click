# Before You Click

<p align="center">
  <strong>Preview the consequences before you break, place or ignite anything.</strong>
</p>

<p align="center">
  A client-side Fabric mod for Minecraft 1.21.1 that predicts block collapses,
  liquid flow and explosion danger before the player acts.
</p>

<p align="center">
  <b>Client-side only</b> · <b>Server friendly</b> · <b>Sodium compatible</b> · <b>Shader compatible</b>
</p>

---

## Preview Before You Act

Hold the preview key while looking at a supported block or holding a supported item.

Before You Click will estimate what may:

- break,
- lose support,
- fall,
- flow,
- react,
- ignite,
- chain into an explosion.

The simulation is completely visual and does not modify the real world.

## Screenshots

### Liquid Flow Preview

<p align="center">
  <img src="2026-08-06_00.47.10.png" alt="Liquid flow preview showing possible water routes" width="90%">
</p>

The liquid preview displays possible horizontal routes, vertical drops, blocked paths and reaction points before the bucket is used.

### Falling Block Preview

<p align="center">
  <img src="2026-08-06_00.47.25.png" alt="Falling block dependency preview" width="90%">
</p>

Unsupported sand, gravel, concrete powder, anvils and compatible modded falling blocks are detected before the supporting block is removed.

### Support Chain Preview

<p align="center">
  <img src="2026-08-06_00.48.01.png" alt="Support chain preview with blocks and torches" width="90%">
</p>

Connected blocks, attached decorations and chained support failures are displayed using clear color-coded overlays.

### Rail Dependency Preview

<p align="center">
  <img src="2026-08-06_00.48.54.png" alt="Rail dependency preview" width="90%">
</p>

Rails use a specialized ribbon-style overlay that follows their shape, including slopes, turns and connected sections.

---

# Features

## Break Outcome Preview

Hold **Left Alt** while looking at a block to preview the likely result of breaking it.

The preview can detect:

- the targeted block,
- directly unsupported blocks,
- chained support failures,
- falling sand, gravel and concrete powder,
- anvils,
- modded `FallingBlock` subclasses,
- connected and ascending rails,
- horizontal and vertical scaffolding dependencies,
- pointed dripstone chains,
- linked halves of doors,
- beds and tall plants,
- wall and floor torches,
- ladders,
- buttons and levers,
- redstone dust,
- repeaters and comparators.

A targeted client-side mixin temporarily treats blocks queued for removal as air during bounded support checks.

This allows many modded support-dependent blocks to work through vanilla `BlockState#canPlaceAt` behaviour without requiring hard-coded mod IDs.

## Liquid Flow Preview

Hold a supported bucket and hold **Left Alt** to preview:

- initial source placement,
- waterlogging,
- horizontal spreading,
- vertical drops,
- nearby holes and ledges,
- blocked placement,
- water and lava reaction locations,
- water evaporation in ultrawarm dimensions,
- placement from fish and other entity buckets.

The fluid model is bounded and approximate.

It does not execute Minecraft's full fluid tick scheduler, infinite-source rules or every possible complex terrain interaction.

## Explosion Danger Preview

Hold **Left Alt** while targeting:

- TNT while holding flint and steel,
- TNT while holding a fire charge,
- beds in dimensions where they explode,
- charged Respawn Anchors in invalid dimensions,
- End Crystals.

The explosion preview can display:

- estimated blast volume,
- explosion wave boundaries,
- estimated affected blocks,
- chained TNT explosions,
- nearby End Crystal reactions,
- detected explosion events,
- individual explosion waves,
- the player's danger status.

Large explosion chains are calculated incrementally across multiple client ticks instead of freezing the game in a single frame.

TNT preview follows Minecraft's normal main-hand and off-hand interaction priority and requires an igniter by default.

Set:

```json
"previewTntWithoutIgniter": true
```

to preview TNT without holding an ignition item.

Explosion results are estimates. Actual destruction depends on blast resistance, ray exposure, shielding, entity state and Minecraft's internal explosion calculations.

---

# Specialized Rendering

Each preview type has its own rendering style:

| Preview type       | Rendering                                 |
| ------------------ | ----------------------------------------- |
| Break dependencies | Color-coded block outlines                |
| Beds               | Simplified full-body outlines             |
| Rails              | Shape-following ribbon overlays           |
| Liquids            | Flow routes, volumes and reaction markers |
| Explosions         | Blast surfaces, waves and affected blocks |
| Player danger      | Context-sensitive HUD information         |

Preview geometry is cached and rebuilt only when the result changes.

Moving the camera does not restart an unchanged simulation.

Releasing the preview key, changing targets, changing held items or leaving the world immediately clears temporary preview data.

---

# Installation

## Requirements

- Minecraft **1.21.1**
- Fabric Loader **0.19.3 or newer**
- Fabric API **0.116.14 or newer**
- Java **21**

## Steps

1. Install Minecraft 1.21.1.
2. Install Fabric Loader.
3. Install Fabric API.
4. Place `beforeyouclick-1.0.0.jar` inside the Minecraft `mods` folder.
5. Launch the game.

Before You Click is **client-side only**.

It does not need to be installed on the server.

---

# Controls

The default preview key is:

> **Left Alt**

The key can be changed from Minecraft's **Controls** screen.

## Hold Mode

Hold **Left Alt** to display the preview.

This is the default activation mode.

## Toggle Mode

Press **Left Alt** once to enable the preview.

Press it again to disable the preview.

Toggle mode can be enabled from the configuration file.

---

# Configuration

On first launch, the mod creates:

```text
config/beforeyouclick.json
```

Available options include:

- hold or toggle activation,
- individual preview enable switches,
- HUD visibility,
- rendering options,
- preview refresh rate,
- simulation limits,
- explosion chain limits,
- TNT preview without an igniter.

Important default values:

```json
{
  "toggleMode": false,
  "previewTntWithoutIgniter": false
}
```

---

# Compatibility

Before You Click is designed to remain lightweight and server friendly.

- Client-side only.
- No custom server packets.
- No required server installation.
- No server-side classes.
- No real-world modifications during simulation.
- Uses Fabric world and HUD rendering callbacks.
- Uses generic `BlockState#canPlaceAt` checks where possible.
- Automatically recognizes modded `FallingBlock` subclasses.
- Works on vanilla and modded multiplayer servers.
- Tested with Sodium.
- Tested with Iris.
- Tested with shaders.

Unknown or unsupported modded blocks fail safely instead of crashing the game.

---

# Known Limitations

Before You Click predicts likely outcomes, but it is not a complete copy of Minecraft's server simulation.

Current limitations include:

- Item frames and paintings are entities and are not included in break-chain previews.
- Blocks controlled by scheduled ticks may not preview perfectly.
- Block entities may require dedicated compatibility support.
- Custom server logic cannot always be predicted by a client-side mod.
- Complex terrain can produce small differences in liquid routing.
- Liquid simulation does not reproduce the complete fluid tick scheduler.
- Explosion destruction is estimated and may differ from the real result.
- Large explosion chains may omit some affected-block overlays to protect performance.
- Piston movement is not simulated in version 1.0.0.
- Complete redstone-state simulation is not included in version 1.0.0.
- Heavily customized modded blocks may require dedicated support.

---

# Building From Source

JDK 21 must be installed and selected for Gradle.

The project declares a Java 21 toolchain and includes the standard Gradle Wrapper.

## Windows

```bat
gradlew.bat clean build
```

## Linux and macOS

```bash
./gradlew clean build
```

The compiled mod will be created at:

```text
build/libs/beforeyouclick-1.0.0.jar
```

Running a build recreates the local `.gradle` and `build` directories.

These directories contain generated files and are not part of the source release.

# License

This project is distributed under the license included in the [`LICENSE`](LICENSE) file.
