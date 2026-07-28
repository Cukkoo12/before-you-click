# Before You Click

**Before You Click** is a client-side Fabric mod for Minecraft 1.21.1 that previews likely consequences before the player acts.

Hold the preview key while looking at a supported block or holding a supported item to see what may break, fall, flow, react or explode.

## Features

### Break outcome preview

Hold **Left Alt** while looking at a block to preview:

- the targeted block,
- directly unsupported blocks,
- chained support failures,
- falling sand, gravel and concrete powder,
- anvils and modded `FallingBlock` subclasses,
- connected and ascending rails,
- horizontal and vertical scaffolding dependencies,
- pointed dripstone chains,
- linked halves of doors, tall plants and beds,
- torches, ladders, buttons and levers,
- redstone dust, repeaters and comparators.

The simulation does not modify the real world.

A small client-only mixin temporarily treats blocks queued for removal as air during bounded support checks. This allows many modded support-dependent blocks to work through vanilla `BlockState#canPlaceAt` behavior without requiring hard-coded mod IDs.

### Liquid flow preview

Hold a supported bucket and hold **Left Alt** to preview:

- source placement,
- waterlogging,
- horizontal spreading,
- vertical drops,
- nearby holes and ledges,
- blocked placement,
- water and lava reaction locations,
- water evaporation in ultrawarm dimensions,
- placement from fish and other entity buckets.

The fluid model is bounded and approximate. It does not execute Minecraft's complete fluid tick scheduler, infinite-source rules or every possible complex terrain interaction.

### Explosion danger preview

Hold **Left Alt** while targeting:

- TNT while holding flint and steel or a fire charge,
- a bed in a dimension where beds explode,
- a charged Respawn Anchor in an invalid dimension,
- an End Crystal.

The preview can display:

- an estimated blast volume,
- explosion wave boundaries,
- estimated affected blocks,
- chained TNT explosions,
- nearby End Crystal chain reactions,
- detected explosion events and waves,
- the player's danger status.

Large chains are calculated incrementally across multiple client ticks instead of blocking the game in a single frame.

TNT preview follows Minecraft's main-hand and off-hand interaction priority and normally requires an igniter. Set `previewTntWithoutIgniter` to `true` to preview TNT without holding one.

Explosion results are estimates. Actual destruction depends on blast resistance, ray exposure, shielding, entity state and Minecraft's explosion calculations.

### Specialized rendering

Different preview types use specialized visuals:

- block outlines for break dependencies,
- simplified full-body bed outlines,
- ribbon-style rail overlays,
- liquid route and reaction markers,
- explosion wave surfaces,
- a context-sensitive HUD.

Preview geometry is cached and rebuilt only when the result changes. Moving the camera does not restart an unchanged simulation.

Releasing the preview key, changing targets, changing held items or leaving the world clears temporary preview data.

## Installation

1. Install Minecraft 1.21.1.
2. Install Fabric Loader 0.19.3 or newer.
3. Install Fabric API 0.116.14 or newer for Minecraft 1.21.1.
4. Put `beforeyouclick-1.0.0.jar` in the Minecraft `mods` folder.

The mod is **client-side only** and does not need to be installed on the server.

## Controls

### Hold mode

Hold **Left Alt** to display the preview.

This is the default mode.

### Toggle mode

Press **Left Alt** once to enable the preview and press it again to disable it.

The key can be changed in Minecraft's Controls screen.

## Configuration

On first launch, the mod creates:

`config/beforeyouclick.json`

Available options include:

- hold or toggle activation,
- individual preview enable switches,
- HUD visibility,
- rendering options,
- refresh rate,
- simulation limits,
- explosion chain limits,
- TNT preview without an igniter.

Default values include:

- `toggleMode`: `false`
- `previewTntWithoutIgniter`: `false`

## Compatibility

- Client-side only.
- No custom server packets.
- No server-side classes.
- No world modifications during simulation.
- Uses Fabric world and HUD rendering callbacks.
- Uses one targeted client mixin for read-only support simulation.
- Uses generic `BlockState#canPlaceAt` checks where possible.
- Automatically recognizes modded `FallingBlock` subclasses.
- Tested with Sodium.
- Tested with Iris and shaders.
- Works on servers that do not have the mod installed.

## Known limitations

- Item frames and paintings are entities and are not included in break-chain previews.
- Blocks controlled by scheduled ticks, block entities or custom server code may not preview correctly.
- Complex natural terrain can produce small differences in liquid routing.
- Liquid simulation is not a complete copy of Minecraft's fluid tick scheduler.
- Explosion destruction is estimated and may differ from the actual result.
- Long explosion chains may show their waves and detected events without displaying every affected-block overlay.
- Piston movement and complete redstone-state simulation are not included in version 1.0.0.
- Some heavily customized modded blocks may require dedicated compatibility support.

## Building from source

JDK 21 must be installed and selected for Gradle.

The project declares a Java 21 toolchain and includes the standard Gradle Wrapper.

### Windows

```bat
gradlew.bat clean build
```

### Linux and macOS

```bash
./gradlew clean build
```

The compiled mod will be created at:

`build/libs/beforeyouclick-1.0.0.jar`

Running a build recreates the local `.gradle` and `build` directories. These contain generated files and are not part of the source release.

## Manual test checklist

### Break previews

- wall and floor torches,
- ladders, buttons and levers,
- redstone dust, repeaters and comparators,
- flat, curved and ascending rails,
- sand, gravel and concrete-powder columns,
- anvils,
- doors, beds and tall plants,
- horizontal and vertical scaffolding,
- pointed dripstone,
- waterlogged slabs, stairs and trapdoors,
- large dependency chains.

### Liquid previews

- water and lava on flat ground,
- nearby holes and ledges,
- cliffs and vertical drops,
- equal-distance routes,
- blocked placement,
- waterlogging,
- existing matching liquids,
- water and lava reactions,
- water evaporation in ultrawarm dimensions,
- fish and other entity buckets.

### Explosion previews

- single TNT,
- two connected TNT blocks,
- long TNT chains,
- main-hand and off-hand igniters,
- `previewTntWithoutIgniter`,
- TNT and End Crystal chains,
- beds in the Nether and End,
- charged Respawn Anchors in invalid dimensions,
- End Crystals,
- player danger HUD,
- stable FPS after chain calculation.

### Cleanup and compatibility

- releasing the preview key clears the overlay,
- changing the target clears outdated results,
- changing held items refreshes the preview,
- leaving the world clears cached data,
- camera movement does not restart unchanged simulations,
- Sodium rendering,
- Iris and shader rendering,
- multiplayer without the mod installed on the server,
- unknown modded blocks fail safely instead of crashing.

## License

See the included [`LICENSE`](LICENSE) file.
