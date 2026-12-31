# Building Citadel Ceremony

Use JDK 21 and the Gradle version for your target. Both versions require Fabric API.

| Minecraft | Fabric Loader | Gradle | Project |
| --- | --- | --- | --- |
| 1.21.4 | 0.16.10+ | 8.12 | [live](live) |
| 1.21.11 | 0.18.2+ | 9.7.1 | [live11](live11) |

Run `gradle -p live classes` or `gradle -p live11 classes` to compile the code without scene data.

To build a playable JAR, supply your own authorized `map.bin` and `show.zip` in `live/src/main/resources/stage/`. Both targets use this directory. If you have a compatible local Citadel 3D JAR, the import helper reads just those two entries.

```sh
python3 tools/import_stage.py /path/to/Citadel-3D.jar
gradle -p live build
```

For 1.21.11 use `gradle -p live11 build` with Gradle 9.7.1. Install the matching JAR from that project's `build/libs/` in your Fabric profile alongside Fabric API.

## Preparing a scene from a world save

[pack.py](live/pack.py) generates stage files from a local world and matching timeline data. It requires Python, NumPy and nbtlib. Run it from `live/` with the directory containing `saves/Citadel/region/` and `cov-skins/` as its argument. It reads the scene CSVs and `show.properties` from the repository's local `config/` folder and overwrites the stage files.

## Testing the trigger

The parser and clock tests run locally with JDK 21, without Minecraft or a server connection.

```sh
javac -d build/tests live/src/main/java/it/cov/Times.java live/src/main/java/it/cov/Premiere.java live/TimesTest.java
java -cp build/tests it.cov.TimesTest
```
