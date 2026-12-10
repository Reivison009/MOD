# Base Finder 1.0.0

Client-side Fabric mod for Minecraft **1.21.5**.

## Features
- Scans loaded chunks for:
  - Chests, Ender Chests, Barrels, Shulker Boxes
  - Hoppers, Furnaces, Dispensers
  - Amethyst clusters and Budding Amethyst
- Listens to storage / amethyst / furnace sounds
- Colored ESP boxes in the world
- HUD with counts and nearest coordinates
- Toggle with **B** key

## Requirements
- Minecraft 1.21.5
- Fabric Loader ≥ 0.16
- Fabric API for 1.21.5
- Java 21

## Build
```
gradlew.bat clean build
```
Output: `build/libs/BaseFinder-1.0.0.jar`

## Usage
1. Install Fabric for 1.21.5
2. Put `BaseFinder-1.0.0.jar` in the `mods` folder
3. Press **B** in-game to enable/disable
