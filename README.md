# Vatra Colonies

Small MineColonies additions for the Vatra modpack (Minecraft 1.20.1, Forge 47).

- **Seasonal planting:** a farm field can have a different crop for each season (Serene Seasons).
  Unlocks when the farm that owns the field reaches level 2.
- **Warehouse manager:** a citizen who packs loose items in a warehouse into crates and blocks, and unpacks them when someone
  needs loose ones. Unlocks at warehouse level 3. Players choose how many stacks of each item stay loose and which items to pack.

## Build
Copy these jars from the pack's `mods` folder into `libs/`, named as in `build.gradle`:
MineColonies, Structurize, BlockUI, Serene Seasons and GlitchCore. Then run `./gradlew build`.
The mod ends up in `build/libs/`.
