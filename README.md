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

## First-time screen hints (1.2.0)
Explains an item screen step by step the first time a player opens it, with a "?" button to replay it. Client only.
Hints come from `assets/<any namespace>/ui_hints/<name>.json` in any resource pack:

```json
{
  "screen": "irons_spellbooks:scroll_forge_menu",
  "button": [221, -23],
  "steps": [
    { "slot": 36, "text": "Put ink in the cup", "label": [-100, 2] },
    { "area": [89, 15, 108, 57], "text": "Choose a spell", "label": [106, -24] }
  ]
}
```

`screen` is the menu type's registered name (`minecraft:inventory` for the player's inventory). Positions count from the panel's
top left corner. `text` can also be a translation key. `showScreenHints` in `config/vatracolonies-client.toml` turns the hints off.
