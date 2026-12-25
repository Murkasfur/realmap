# Roadmap

Ideas, not promises. The code already has a place for each of them.

## Other loaders and Minecraft versions

Candidates, following the versions Tellus supports: Fabric 1.21.1, then 1.20.1, 1.21.11, 26.2 and 26.3.

- Loader code lives only in the `neoforge` package. A port adds its own package that implements `Platform` and `Config.Store`, calls `RealMap.init` at start and `RealMap.clientTick` every tick, and registers the two key bindings.
- `PortabilityTest` fails if shared code starts using NeoForge classes.
- Minecraft versions differ mostly in drawing. That part is in `Overlay`, `MapControls`, the texture handling in `Tiles` and the `mixin` package. `TileGrid` and `CacheRules` do not use Minecraft at all.

## Other map mods

JourneyMap is the first candidate. An integration needs the map's position, its scale and a transform to the screen, then calls `Overlay.draw`. Tile loading, layers and credits are shared.

## Other Earth generators

Implement `ScaleSource` in the `scale` package and add one line to `GENERATORS` in `WorldScale`.

## More map pictures

Add an entry to `Layer` with the address, the deepest zoom and the credit line, plus its name in every file in `lang`. Check first that the server's rules allow use in apps. `TranslationsTest` checks that no language is missed.
