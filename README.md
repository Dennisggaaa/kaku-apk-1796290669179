# SUNSET DISTRICT — Android sandbox prototype

A native Kotlin Android free-roam city prototype using GLSurfaceView and OpenGL ES 3.0. The city geometry and HUD assets are generated procedurally; no external 3D engine is required.

## Implemented systems

- Landscape immersive Android activity.
- OpenGL ES 3.0 context with GLSL ES 3.00 lighting and distance fog.
- Procedural city blocks, roads, sidewalks, facade details, trees and street lights.
- Daytime / warm sunset / night sky color cycle.
- Third-person character and vehicle cameras.
- Multitouch movement and independent camera look.
- Three civilian vehicle classes (muscle, sport, SUV) and police cruisers.
- Arcade acceleration, reverse, steering, drift-like grip differences and building collision response.
- Traffic simulation, pedestrian wandering and fleeing.
- Five-level wanted meter, police pursuit and non-graphic projectile interactions.
- Five selectable sandbox weapon modes.
- Vehicle spawning and a basic $500 vehicle repair / performance service.
- Canvas HUD with radar, nearby traffic and police markers, clock, money, health, armor, weapon and wanted stars.
- Procedural bitmap radar, asphalt, facade and grass texture generators.

## Controls

- Left side: movement / throttle and steering.
- Right side: camera look. Both sides can be touched simultaneously.
- ENTER VEHICLE / EXIT VEHICLE: enter the nearest traffic car or leave the current car.
- SPAWN CAR: spawn the next civilian car class nearby.
- UPGRADE: spend $500 while driving to repair and slightly boost the current car.
- FIRE: use the selected weapon mode.
- WEAPON: cycle Fist, Pistol, SMG, Shotgun and RPG.

## Build

Requirements: JDK 17, Android SDK platform 34, Android build-tools 34.0.0, Gradle 8.9.

```bash
gradle wrapper --gradle-version 8.9
./gradlew assembleDebug
```

APK output:

`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions builds the debug APK on every push to `main`.

## Current prototype boundaries

This is an original small-scale sandbox prototype, not a recreation of GTA: San Andreas and not an AAA game. City and character meshes are still procedural primitive geometry. The generated asphalt / facade / grass bitmaps are available as procedural assets, while most world surfaces are currently rendered with flat material colors. The vehicle simulation is arcade-oriented rather than a full rigid-body solver; there is no complete animation rig, authored 3D asset pack, detailed sound design, full traffic navigation graph, mission system or complete pause/map menu. Device performance and gameplay still need on-device testing.
