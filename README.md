# Citadel Ceremony

[Download for Minecraft Java 1.21.4 or 1.21.11](https://saintgeorgeee.github.io/citadel-ceremony/)

A client-side Fabric mod that plays a 3D ceremony for the first finish of Citadel of Void on BoatLabs. The camera, players and scenery render locally. Other players online can appear in the crowd.

Independent community project. This repository contains the mod source for **Minecraft Java 1.21.4 and 1.21.11**. Release JARs include the stage and performances. Music is optional and not included.

## Before you join

**Automatic participation is on by default and can interrupt a run.** On BoatLabs, the mod can send `/tt CitadelOfVoidFloor12`, switch you to Spectator, fly your player to a seat and switch back to Adventure. These actions change your actual position and game mode. Check server rules and permissions first.

- Use `/cov3d off` to disable automatic checks and travel. The setting persists. Use `/cov3d on` to enable them again.
- Hold **Del or Backspace for 3 seconds** during the countdown to skip. Hold **Esc for 3 seconds** during playback to leave. If interrupted in Spectator, move to safe ground before using `/gamemode adventure`.
- If the Citadel was already beaten when you joined, wait for the confirmation and use `/citadelceremony`. This starts a 15-second countdown with real travel. Stand still outside a vehicle. There is no preview before a confirmed finish.
- Click **Stop music** in chat or run `/cov3d stopmusic` to end the soundtrack. The volume follows Master and Jukebox/Note Blocks.

## How the premiere starts

On `mc.boatlabs.net` or `boatlabs.net`, the client checks `/t times CitadelOfVoid` shortly after joining and then on five-minute clock boundaries. It hides the matching leaderboard response. A partial first-place result followed by a finish arms the countdown. A finish on the first valid check unlocks the command without starting travel.

Each client uses its own clock and player list. Clock drift, late responses and different tab lists can affect playback and seating. The [watcher](live/src/main/java/it/cov/Watch.java), [parser](live/src/main/java/it/cov/Times.java), [clock](live/src/main/java/it/cov/Premiere.java) and [travel code](live/src/main/java/it/cov/Travel.java) show the exact conditions.

## Build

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
## Optional soundtrack

Enable a resource pack containing `assets/covsheep/soundtrack.wav` and a compatible `pack.mcmeta`, or put a local WAV at `config/cov3d/soundtrack.wav` in the Minecraft instance. The local file takes priority. Use signed 16-bit little-endian PCM WAV, preferably stereo at 44.1 kHz. The track starts with the film and can continue after the screen fades. Without a track the ceremony plays silently. Only use audio you have permission to use.

[pack.py](live/pack.py) generates stage files from a local world and matching timeline data. It requires Python, NumPy and nbtlib. Run it from `live/` with the directory containing `saves/Citadel/region/` and `cov-skins/` as its argument. It reads the scene CSVs and `show.properties` from the repository's local `config/` folder and overwrites the stage files.

## Test the trigger

The parser and clock tests run locally with JDK 21, without Minecraft or a server connection.

```sh
javac -d build/tests live/src/main/java/it/cov/Times.java live/src/main/java/it/cov/Premiere.java live/TimesTest.java
java -cp build/tests it.cov.TimesTest
```

## License

[MIT](LICENSE) covers the source code. Third-party assets and recordings are excluded.
