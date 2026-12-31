# Citadel Completion Tribute

**ALL SCENES WERE HUMANLY ACTED**

A Minecraft mod celebrating Sheepflub6 and the first finish of Citadel of Void on BoatLabs.

[Download for Minecraft Java 1.21.4 or 1.21.11](https://saintgeorgeee.github.io/citadel-tribute/)

Put the JAR in your `mods` folder alongside Fabric API. Launch Minecraft with Fabric and join `mc.boatlabs.net`.

## How to join

**Already online?** The mod checks on join and every 6,000 world ticks (about five minutes). Version 2.4.1 targets ticks 2,447, 8,447, 14,447 and so on to match the five-minute checks in 2.3.7. Server lag or restarts can shift that alignment. It retries once after five seconds if there’s no valid reply. Clients that see checkpoints turn into a finish aim for the same start, 15 seconds after the check boundary. Get out of your boat and stand still to join. The tribute can start in the background, including from the pause menu and vanilla settings. Use `/cov3d off` before switching apps if you want to skip automatic travel.

**Joined after the finish?** Once the mod confirms a finish, it saves it for this Minecraft instance and stops checking, even after a restart. Use `/citadelceremony rewatch` when you’re ready. Rewatch includes travel.

## Before you race

**The tribute moves your player and can interrupt a run.** It may teleport you to Floor 12, then flies you to your spot in Spectator and switches you back to Adventure.

- Hold **Del or Backspace for 3 seconds** during the countdown to skip.
- Hold **Esc for 3 seconds** to leave. If you’re still in Spectator, move to safe ground before switching back to Adventure.
- Use `/cov3d off` to disable automatic checks and `/cov3d on` to turn them back on.

## Music

Music is optional and isn’t included. [Make a resource pack from your own MP3](https://saintgeorgeee.github.io/citadel-tribute/music.html) and enable the ZIP in Minecraft. Conversion happens in your browser.

Use `/citadelceremony music` to check the active source and `/cov3d stopmusic` to stop playback. A local `config/cov3d/soundtrack.wav` takes priority over resource packs.

[Build from source](BUILDING.md) · [MIT license](LICENSE) for code only
