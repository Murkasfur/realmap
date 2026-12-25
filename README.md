# Tellus: RealMap

Shows the real-world map on [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map) and [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap) while you play on a real-scale Earth made by [Tellus](https://modrinth.com/mod/tellus). Your explored map stays visible underneath.

![Downtown Toronto at 1:15 with the street map on top](docs/streets.png)

## What it adds

- A real map on the full-screen map and on the minimap, each with its own on/off button
- Three pictures to choose from: streets, topographic and satellite
- An opacity slider, from a light hint to fully covering
- Translations into 21 languages besides English
- Key bindings for both maps (unbound by default, see Controls > Tellus: RealMap)

| Topographic | Satellite | Minimap |
|---|---|---|
| ![Topographic layer](docs/topo.png) | ![Satellite layer](docs/satellite.png) | ![Minimap](docs/minimap.png) |

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.200 or newer
- Xaero's World Map 1.47.x and Xaero's Minimap 26.6.x (newer lines are blocked until they are checked, because the mod hooks into Xaero's internals)
- Tellus 0.8.1+ for automatic positioning in single player
- An internet connection

The mod is client-side. On a server, set `worldScale` (metres per block) in `config/realmap-client.toml` yourself. The overlay only appears in the Overworld.

## Network use

Map pictures are downloaded from the selected map server for the area you look at. That server sees your IP address and which tiles were requested. Nothing else is sent. Pictures are kept in `realmap-tiles` in the game folder. Once one passes the server's expiry time, the mod asks the server whether it changed before using it again. Pictures that expired over a week ago are deleted at the next start. If a server refuses requests, the mod leaves it alone for at least five minutes, or an hour when it is blocked.

To use another server, set `customTileUrl`, `customCredit` and `customMaxZoom` in the config. Please keep to that server's usage policy.

## Map credits

- Streets: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors
- Topographic: map data © OpenStreetMap contributors, SRTM; map style © [OpenTopoMap](https://opentopomap.org) (CC-BY-SA)
- Satellite: [Sentinel-2 cloudless](https://s2maps.eu) by EOX IT Services GmbH (Contains modified Copernicus Sentinel data 2016 & 2017), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

## Building

Java 21 is needed.

```
./gradlew build
```

The jar appears in `build/libs`.

Plans and where to start are in the [roadmap](docs/ROADMAP.md).

## Contact

Murkas, info@murkas.net. Bugs are welcome in [Issues](https://github.com/Murkasfur/realmap/issues).

Licensed under the [MIT License](LICENSE). This is an unofficial add-on, not affiliated with Tellus, Xaero or the map providers.
