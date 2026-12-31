# Citadel Ceremony

A client-side Fabric mod that plays a 3D ceremony for the first finish of Citadel of Void on BoatLabs. The camera, players and scenery render locally. Other players online can appear in the crowd.

Independent community project. This repository contains the mod source for **Minecraft Java 1.21.4 and 1.21.11**. The map, performances, skins and soundtrack are separate. A source checkout alone cannot play the original ceremony.

## Before you join

**Automatic participation is on by default and can interrupt a run.** On BoatLabs, the mod can send `/tt CitadelOfVoidFloor12`, switch you to Spectator, fly your player to a seat and switch back to Adventure. These actions change your actual position and game mode. Check server rules and permissions first.

- Use `/cov3d off` to disable automatic checks and travel. The setting persists. Use `/cov3d on` to enable them again.
- Hold **Del or Backspace for 3 seconds** during the countdown to skip. Hold **Esc for 3 seconds** during playback to leave. If interrupted in Spectator, move to safe ground before using `/gamemode adventure`.
- Use `/cov3d` or **K** for a local preview without travel. Stand still outside a vehicle.
- Click **Stop music** in chat or run `/cov3d stopmusic` to end the soundtrack. The volume follows Master and Jukebox/Note Blocks.

## How the premiere starts

On `mc.boatlabs.net` or `boatlabs.net`, the client checks `/t times CitadelOfVoid` shortly after joining and then on five-minute clock boundaries. It hides the matching leaderboard response. A partial first-place result followed by a finish arms the countdown. Joining after a finish skips the premiere.

Each client uses its own clock and player list. Clock drift, late responses and different tab lists can affect playback and seating. The [watcher](live/src/main/java/it/cov/Watch.java), [parser](live/src/main/java/it/cov/Times.java), [clock](live/src/main/java/it/cov/Premiere.java) and [travel code](live/src/main/java/it/cov/Travel.java) show the exact conditions.

## Build

Use JDK 21 and the Gradle version for your target. Both versions require Fabric API.

| Minecraft | Fabric Loader | Gradle | Project |
| --- | --- | --- | --- |
| 1.21.4 | 0.16.10+ | 8.12 | [live](live) |
| 1.21.11 | 0.18.2+ | 9.7.1 | [live11](live11) |

Run `gradle -p live classes` or `gradle -p live11 classes` to compile the code without scene data.

To build a playable JAR, supply your own authorized `map.bin` and `show.zip` in `live/src/main/resources/stage/`. Both targets use this directory. If you have a compatible local Citadel 3D JAR, the import helper reads just those two entries. Add `--audio` only if you have permission to use the embedded recording.

```sh
python3 tools/import_stage.py /path/to/Citadel-3D.jar
gradle -p live build
```

For 1.21.11 use `gradle -p live11 build` with Gradle 9.7.1. Install the matching JAR from that project's `build/libs/` in your Fabric profile alongside Fabric API. For a local soundtrack, put a stereo 16-bit PCM WAV at `config/cov3d/soundtrack.wav` in the Minecraft instance.

[pack.py](live/pack.py) generates stage files from a local world and matching timeline data. It requires Python, NumPy and nbtlib. Run it from `live/` with the directory containing `saves/Citadel/region/` and `cov-skins/` as its argument. It reads the scene CSVs and `show.properties` from the repository's local `config/` folder and overwrites the stage files.

## Test the trigger

The parser and clock tests run locally with JDK 21, without Minecraft or a server connection.

```sh
javac -d build/tests live/src/main/java/it/cov/Times.java live/src/main/java/it/cov/Premiere.java live/TimesTest.java
java -cp build/tests it.cov.TimesTest
```

## License

[MIT](LICENSE) covers the source code. Third-party assets and recordings are excluded.
