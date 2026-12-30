# Metal Frame Warp 0.1.0 (experimental)

Turns the finished world image to the newest mouse angle just before it is shown. Looking around feels closer to your
hand at the same FPS. Made for Pure Metal on Apple Silicon; also runs on Minecraft's own Vulkan renderer.
This is an original implementation. It contains no NVIDIA code and is not Reflex.

## Install
Minecraft 26.4 or 26.4.1, Fabric Loader 0.20.1+, Java 25. Put the jar in `mods` next to Pure Metal. Fabric API is not needed.

## Use
F7 turns it on and off. Settings are in `config/metal-frame-warp.properties` (restart after editing):

- `holdHandStill` keeps your hand and item from moving with the warp
- `maxDegrees` is the largest correction; lower it if edges stretch too much
- `logStats` writes FPS and the average late turn to the log every 5 seconds
- `toggleScancode` is the SDL scancode of the toggle key (64 = F7)

## Limits
- Camera turning only. Walking, clicks and mobs are not faster.
- Screen edges stretch briefly on fast turns.
- Off in third person, in menus, with the cinematic camera, and while sleeping.
- It does not create extra frames.

## Build
`./gradlew build`. `./gradlew runHarness` runs the in-game picture test.
