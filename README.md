# Vatra Colonies

Small MineColonies additions for the Vatra modpack (Minecraft 1.20.1, Forge 47).

- **Seasonal planting:** a farm field can have a different crop for each season (Serene Seasons).
  Unlocks when the farm that owns the field reaches level 2.
- **Warehouse manager:** a citizen who packs loose items in a warehouse into crates and blocks, and unpacks them when someone
  needs loose ones. Unlocks at warehouse level 3. Players choose how many stacks of each item stay loose and which items to pack.
- **Shynkar:** a citizen who runs the tavern and brews beer in the DrinkBeer kegs standing in it. Works from tavern level 1. Asks for
  ingredients and empty mugs, fetches water without a bucket, and keeps the beer in the tavern. Players choose which beers to brew and
  how many mugs of each to keep. Beers that need rarer things start switched off.

## Build
Run `./get-libs.sh` once, then `./gradlew build` with Java 17. The mod ends up in `build/libs/`.
The script downloads the mods we compile against (MineColonies, Structurize, BlockUI, Serene Seasons and GlitchCore) into `libs/`,
in the versions the pack uses. To change one, update its URL and hash there and its version in `build.gradle`.

## Releasing
GitHub Actions builds every push; the jar is attached to the run as `mod-jar`. To release a version:

1. Set `mod_version` in `gradle.properties` and push it to `main`.
2. Tag that commit with the same version and push the tag: `git tag vX.Y.Z && git push origin vX.Y.Z`.

The build then creates a GitHub release with the jar attached. It fails if the tag and `mod_version` differ.

## Art for item screens (1.3.0)

`assets/<any namespace>/ui_screens/<name>.json` in a resource pack replaces an item screen's panel with a picture of any size:

```json
{
  "screen": "irons_spellbooks:scroll_forge_menu",
  "texture": "irons_spellbooks:textures/gui/scroll_forge.png",
  "picture": "vatra:textures/gui/scroll_forge.png",
  "at": [-19, -45],
  "sprites": "vatra:textures/gui/scroll_forge_parts.png",
  "moves": [ { "sprite": [176, 0, 17, 15], "by": [0, 5] } ]
}
```

`texture` is the file the mod normally draws, `picture` is square (`size`, 256 by default) and `at` is where it starts, counted from the
panel's top left corner. `sprites` (256x256) holds moving parts at the mod's own positions; `moves` shifts one of them on screen.
Only the open screen changes, so other uses of the texture, such as JEI pages, keep their look.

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

## Lower memory use on Linux (1.4.0)
Every 30 seconds the mod asks Linux to take back memory the game has already freed. Without it, the C library holds on to that memory
and the game's total can grow by gigabytes while travelling. Runs on clients and servers; does nothing on Windows and macOS.

## Old worlds leave memory after a change of dimension (1.13.0)
The game makes a new client world for every trip to or from the Nether or the End. Valkyrien Skies, Distant Horizons and Cold Sweat kept
the old ones, with all their chunks, until the game ran out of memory. `EntitySectionStorageMixin` makes Valkyrien Skies' ship listener
weak, and `client/OldWorlds` clears what the other two remember of worlds the player has left. Written against Valkyrien Skies
2.3.0-beta.12, Distant Horizons 3.4.1 and Cold Sweat 2.3.13; if one of the last two changes, the log says it couldn't be cleared.

Ten seconds after a change of dimension the old world's own chunk list and Fabric's copy of it (`fabric_getLoadedChunks`) are emptied too,
because a few mods still remember one old world and Distant Horizons can hold one until its jobs are done.

Two leaks on the world's side are fixed as well:
- `LeftAnimals`: Cold Sweat only forgot creatures that died, not those whose area was unloaded. They are now forgotten when they leave the world.
- `FamilyMixin`: Dynamic Trees added a branch block to its family's list for every tree that grew. Each block is now listed once.

## New worlds no longer freeze with giant ore veins (1.4.1)
Large Ore Deposits rereads its vein list when a player joins their own world. If the world was still generating at that moment, it froze.
The mod now skips that second read (`OreVeinReloadMixin`). Dedicated servers were never affected. A `/reload` still rereads the list.

## Supply Crate (1.5.0)
A player's first supply camp or ship in a world also gives a barrel of building materials that match the placed style. The contents
are in a data pack file, `data/vatra/supply_crates.json`: `default`, and `styles` by the style pack's name. Without that file no crate
is given.

## Building style notes (1.5.1)
A resource pack can replace a style's description in the style picker with the text `vatra.style_note.<style name>` in any language file.
Styles without one keep their own description.

## Skill effects (1.6.0)
Vatra's skill trees are data files for Pufferfish's Skills, in the pack. Skills that need code give the player a tag such as
`vatra.skill.double_wood`, and the classes in `skills/` check that tag. Machines, fake players and citizens never have it.
Now there: Double Wood, Seed Pouch (only Dynamic Trees), Good Harvest, Coal Sack, Green Thumb, Patient Angler, Tools for Life and
Child of the Carpathians. The mod also gives the Hutsul tree (`vatra:hutsul`) experience for felled trees by their size, ores (not with
Silk Touch, less after 40 in ten minutes), ripe crops and fish. Needs Dynamic Trees; Pufferfish's Skills is optional.

### Kozak (1.7.0)
The Kozak tree (`vatra:kozak`) covers sabres, spears, two-handed swords, axes and maces, shields, riding and a hidden school.
`skills/Weapons.java` sorts weapons by their Epic Fight type, `skills/KozakEvents.java` has the skills, `mixin/epicfight/` changes
stamina cost, knockback and spear reach. Experience comes from damage to enemies (600 for a zombie-sized one, a quarter after 40 kills in
one place in ten minutes). Finishing a school gives a title after the name; the pause menu or `/mytitle` switches it. Forest Keeper and
Master Engineer are for learning the whole Hutsul or Maister tree. Needs Epic Fight 20.9.7.

### Plastun (1.8.0)
The Plastun tree (`vatra:plastun`) covers bows, crossbows, tamed animals, knives, poison, stealth and a hidden forest school, all in
`skills/PlastunEvents.java`. `skills/SkillAttributes.java` has five stats the player's own game must know (drawing, loading, walking while
loading, sneaking, forest walking). Knife hits, shots and hunting give Plastun experience; shots over 30 blocks and hits from hiding give 25% more.
`CustomHumanoidMobPatchMixin` also stops a crash in Epic Fight when a Recruits guard has no list of attacks (seen after `/reload` in single-player).

### Molfar (1.9.0)
The Molfar tree (`vatra:molfar`) covers general magic and all nine schools of Iron's Spellbooks. The code is in `skills/MolfarEvents.java`, and
`mixin/spells/` changes mana cost, casting time and the mana check. Mana discounts and extra spell levels are stats (`vatracolonies:fire_cost`,
`fire_level` and so on), because the player's own game shows them. Experience comes from spell damage to enemies, summoned creatures (75%), healing,
and a little from casting. An enemy frozen by Frozen Solid can't be frozen again for 6 seconds. Blood Price takes half a heart per 10 missing mana.
Needs Iron's Spellbooks 3.4.0.7.

### Maister (1.10.0)
The Maister tree (`vatra:maister`) is the engineer's. The code is in `skills/MaisterEvents.java`.
- **Locked recipes:** an item in the tag `vatra:maister/<skill>` can only be crafted by a player with that skill. The pack fills the tags. The check
  sits in the game's own result slot (`mixin/ResultContainerMixin`), so it covers crafting tables and the inventory. Create's crafters, mixers and
  presses can never make locked items, and a player can only teach citizens what they can make.
- **Engineer's plans:** machines made in Mechanical Crafters have no player to check, so their recipes use up a plan, and the plan is what's locked.
- **Better gear:** enchantments from skills are put on while the item is in the result slot, so the player sees them first. Golden Hands gives at most
  level 3 and stays the same until one of that item is really crafted. A grindstone gives no experience for these items.
- **Experience:** machine parts and metal gear by number of ingredients, ingots taken from furnaces, and anvil repairs. Repeating the same item gives a quarter.

### Skill books (1.11.0)
Books found in chests that give experience in one skill tree, 36,000 (ten minutes of play) each. The code is in `books/`.
- **Reading:** it counts on the last page, once per player for each book, and is kept after death. Not in creative mode. One copy can serve a whole server.
- **Texts:** `vatracolonies.book.<id>.<page>` in the language file, six pages each, at most 14 lines of 114 pixels.
- **Where they are:** `data/vatracolonies/loot_modifiers/books_*.json` match loot table names: libraries 40%, villages 15%, other chests 6%. The player who
  opens the chest gets a book they haven't read, until they've read them all.

### Jewellery
Six rings and six necklaces with a small bonus while worn in a Curios slot (the pack gives players 2 ring slots and 1 necklace slot). The code is in
`jewellery/`: `Jewellery.java` is the table of pieces and bonuses, `WornPiece.java` is what Curios asks about them.
- **Bonuses** are attributes of other mods, looked up by name. One that doesn't exist is skipped, and without Curios the pieces are ordinary items.
- **Wearing:** only one of the same piece at a time, and only in its own slot, not in Curios' general slot.
- **Tooltip:** Curios lists the attributes by itself. Where that is unclear or wrong ("+0.5 Knockback Resistance" for 5%), our own text
  `vatracolonies.jewellery.<id>.<n>` replaces it.
- **Recipes and chests** are in the pack: `kubejs/server_scripts/jewellery.js`.

### Balance (1.12.0)
Damage per second against one standing target, measured in the game: no skills and iron, one finished school and diamond, whole tree and netherite.

| | Start | One school | Whole tree | Whole tree, 15 armour |
|---|---|---|---|---|
| Sabre | 10 | 36 | 51 | 44 |
| Spear | 9 | 31 | 46 | 41 |
| Two-handed sword | 10 | 31 | 42 | 38 |
| Axe / mace | 9 | 30-33 | 43 | 40 |
| Knife | 12 | 34 | 67 | 62 |
| Bow | 8 | 29 | 60 | 52 |
| Crossbow | 6 | 29 | 55 | 50 |

Spells over 30 seconds: 16-22 with one school (up to 31 in the first 10 seconds) and 35-67 with the whole tree. Holy does 3 and 9, because it heals.
Epic Knights' armour-piercing and silver weapons use their own damage types, which `KozakEvents.striker` has to accept, or no skill works with them.

### Clean server shutdown (1.12.0)
`server/CleanShutdown.java`. Custom NPCs, Recruits and Distant Horizons leave threads running, so a dedicated server stayed open after
"stop" once a player had joined. The first two are closed by name. If anything is still running 10 seconds after the world is saved, the
server ends itself and logs which threads were left.

### Fresh Animations next to Epic Fight (1.14.0)
`client/FightersKeepLooks.java`, `FilePackResourcesMixin`. Epic Fight animates zombies, endermen, piglins and 20 or so more creatures itself. Fresh
Animations' textures for them have no eyes, because its own models add them. The game is told that pack doesn't have the models and textures of
those creatures, so they stay as Epic Fight shows them and everything else (horses, wolves, cows) gets the new animations. The pack isn't edited.

### Living main menu (1.17.0, draft)
A campsite at night behind the title screen, with the player's character by the fire. Off by default: `[livingMenu] enabled` in
`config/vatracolonies-client.toml`. The code is in `menu/`, the scene in `assets/vatracolonies/menu_scene/campsite.json` (building plan from
MineColonies' own jar, camera, seat, walking path). F3+T reads that file again. The `testKeys` setting adds W, L and J on the title screen.
- It replaces the vanilla panorama, so a FancyMenu layout with a background of its own hides it, and FancyMenu's buttons and texts sit on top.
- Blocks are lit once and kept in two buffers, moonlight and firelight; only the fire's strength changes per frame. A joined world frees them.
- Blocks drawn by code (chests, beds, signs, banners) can't be shown without a world and are left out.
- `CampLight`, `Camper`, `CamperBody` and `Pose` don't use the game's classes, so poses can be checked outside the game.

**Changing the skin.** `SkinScreen` is opened by a FancyMenu button (action "open screen", value `studio.boloto.vatracolonies.menu.SkinScreen`), so keep
its name and its constructor without parameters. A picture is dropped in, chosen in a file window or picked from the `skins/` folder in the game folder; the camper tries it on.
- `SkinPicture` checks and converts (64x64, or old 64x32), and every picture is written anew before it is saved or sent.
- Only "Yes" on the second step sends anything. `SkinUpload` sends the skin and the player's session token to one fixed Minecraft address. **Never log an
  exception from it:** Java's messages can quote the token.
- `[livingMenu] skinUploadTest = true` sends nothing and pretends that it worked. It also works without a Minecraft account.
- After a change, `PlayerInfoMixin` shows the new skin on the player in worlds until the game restarts.

## Building window and woods (1.42.0)

- **Window** (`menus/BuildMenu`): replaces Structurize's build tool. Category, building, then style, variant and starting wood. Structurize's own window
  stays alive behind it: it knows the position, the ground height and what may be built. `newBuildingWindow = false` in the config brings the old one back,
  and it also opens by itself if ours breaks. City view comes from RTS Camera 0.4.0 or newer; without that mod there is no button.
- **Woods** (`plans/`): the wood is part of the pack's name, `Medieval Oak (Fir)`. MineColonies saves that name with each building, so upgrades, repairs and the
  builder's requests keep the wood by themselves. `StructurePacksMixin` answers such names by loading the plan and repainting it. Only the wood a building
  starts with is swapped; woods that come in at later levels stay. A piece a wood doesn't have uses the closest wood (`Woods.CLOSEST`).
- **What can be built** (`resources/vatra_plans/catalogue.json`): made by scripts in the workspace, not by hand. `starting_woods.json` holds each plan's own wood.
- **Our redecorated plans** sit in `resources/vatra_plans/<style>/<path>` and are used in place of the style's own file.

## Bug reports (1.21.0)
Package `report`. `ReportScreen` is the "Report a bug" form, `CrashScreen` appears on the main menu after a crash. `LogCleaner` removes names, addresses, chat and
sign-in tokens from logs before anything is sent. The picture is sent as it is. Address: `[bugReports] address` in `vatracolonies-client.toml`; empty means reports are
only saved in `vatra-reports/`. Nothing is sent unless the player presses Send.

## Vatra's own music (1.22.0)
Reactive Music plays either its built-in songs or a custom list, never both. The pack's list is `resourcepacks/VatraMusic/ReactiveMusic.yaml`
with its songs in `music/`. `SongLoaderMixin` takes any song missing from that folder out of Reactive Music itself.
Names that start with `minecraft/` are Minecraft's own songs (1.46.2): `minecraft/game/calm1` is `minecraft:sounds/music/game/calm1.ogg`. `SoundtrackPlayer` reads
them from the player's own game files, so no Mojang music is in the pack, and evens out how loud they are.

**Battle music (1.55.0).** `music/BattleWatch` (server) looks once a second whether a player is in a battle: 5 enemies after them or their people, one with 80 health, a boss, a raid or siege,
citizens being hurt, another player, ship cannons (3 shots), 2 of their own soldiers fighting, or 15 seconds of blows. The numbers are in the world's `serverconfig/vatracolonies-server.toml`,
`[battleMusic]`. It sends the kind of battle to that player's game, where `music/BattleMusic` fades the calm song out in 1.5 seconds and plays from
`resourcepacks/VatraMusic/battle.json` (kinds `battle`, `siege`, `duel`, `sea`, `boss`, and `bosses` by creature id; an empty kind uses `battle`). 8 seconds after the fight it fades out over 5 seconds,
then 10-30 seconds of silence before Reactive Music goes on. `ReactiveMusicMixin` hands over its player (Reactive Music 1.3.5 for Forge since 1.57.0).

**Bosses and big creatures (1.58.0).** Boss songs are only for the entity type tag `vatracolonies:boss_music` (everything in `forge:bosses`, the warden, the dead king). One creature with `strongEnemyHealth` (80) or more that attacks starts the big-fight songs, from up to 48 blocks away: dragons, cyclopes, gorgons, hydras. Low health (`DYING`) counts for a minute after the last moment of it, so music doesn't flip while healing.

**Places (1.56.0, changed in 1.57.0).** Reactive Music 1.3.5 only calls falling snow `SNOW` and only looks at Forge's groups of biomes. `music/Places` adds lying snow on most of nine spots around the player (so winter counts) and Minecraft's own groups for `BIOMETAG` (forest, beach, river, badlands...).
The first entry in the list whose events are all true wins, and a song always plays to its end.

## Builders that don't get stuck (1.56.1)
MineColonies' builder picks a place to stand for each block and never gave up on it. Once down from a wall he couldn't climb again, he walked in circles. `EntityAIStructureBuilderMixin`: after 20 seconds on one block he picks another place, after three tries he places the block from where he is. Tested with the Original sawmill 5: stuck before, finished in 24 minutes after.

## Battle mode and stamina (1.26.0)
- `client/AutoBattle`: battle mode follows the held item. Only a change of slot or item decides, so the key's choice stays until then. Food and
  drinks change nothing. Axes that chop never turn it on; war axes are weapons because Epic Fight's `battle_autoswitch_items` names them.
- A weapon in hand keeps battle mode on, the key does nothing (1.38.0; `[weapons] alwaysInBattleMode`). Shears cut webs as fast as a sword.
- `fighting/Axes`: outside battle mode an axe that chops can't hurt creatures.
- `fighting/Stamina`: sprinting and jumping use Epic Fight's stamina. Numbers: `config/vatracolonies-common.toml`, on the server.
  Costs are points of the *starting* maximum, so more stamina lasts longer (1.38.0): 15% to start running, 15% per jump, the other 85% lasts 15 seconds.
  Recovery starts 3 seconds after the last run or jump and a new life starts full. The wait is counted in server ticks (1.37.1): a player's own clock restarts after a death.
- `client/SkillPointToast`: a new skill point is a toast instead of a chat line, and the skill screen's tooltip shows the cost.

## Player HUD (1.26.0)
Package `hud`, one overlay in place of the hotbar layer: `PlayerPanel` (portrait, bars, armour, body condition), `SmallPanels` (mount, later party members), `Effects`,
`Hotbar` (items, experience or jump, air). `VatraHud` hides the pieces it replaces by their overlay names, `BattleModeGuiMixin` hides Epic Fight's stamina bar.
`Vitals` keeps what the bars show, which runs after the real numbers.
Settings: `[hud]` in `vatracolonies-client.toml` (`newHud`, `lessMotion`, `effectsTop`, `panelSize`: percent, rounded so that pixels stay even, 75 = two thirds at interface size 3). Other portrait frames: `textures/gui/hud/frame_NAME.png`, 64x84, flat on the
right with a 40x40 window at 18, 22; `PlayerPanel.frame` picks one. Spectators, and views through another camera, keep Minecraft's own behaviour.

- **Temperature** (`ColdBody`, 1.31.0): Cold Sweat keeps two. The air (-4 to 4) hangs ice from the strip or lights flames along it, and only -4 and 4 change the
  body's core. The core fills the small face from the bottom, blue or orange, and flashes from 100 on, when it hurts. A thermometer turns the word into degrees.
- **Looks** (`HudLook`, `skills/Looks`): the title decides the decoration, `/vatra_look PLAYERS LOOK` (admins, stories) overrides it and `title` gives it back. A look is
  four pictures in `textures/gui/hud/look/` drawn over the untouched bars, plus colours for the metal and the fire. The ring round Xaero's minimap hangs on `MinimapRendererMixin`.

### Citizens move like Fresh Animations (1.32.0)
Citizens walk, run, stand, sit and work with the movement of **Fresh Animations: Player Extension by FreshLX** (https://modrinth.com/resourcepack/fa-player-extension). `citizens/Formulas.java`
reads the formulas from the pack's own unchanged file, `resourcepacks/FA+Player-v1.1.zip`, when the first citizen is drawn, and turns them into a class, which takes about 2 microseconds per
citizen (walking through them took 83). `citizens/CitizenMoves.java` fills in what is known about the citizen and puts the shared models back afterwards. The pack must **not** be switched on
in the resource pack list: it would also change real players, who belong to Epic Fight. Without the file citizens move as Minecraft has them. For a newer version of the pack, change `FILE`.
Women's steps are shorter under a skirt (`dress`, `skirt`, `NobleDress`), which hangs straight and swings along. Off switch: `[citizens] livelyMovement`.
The pack's terms allow it in a modpack unedited, and ask for credit when it is built upon. Never copy its files into this mod.

## Vatra's own menus
Package `menus`. `ScreenSwap` puts our screens where the game opens its own; each has a switch in `[menus]` of `vatracolonies-client.toml`, which gives back the usual
screen with its FancyMenu layout. If one of ours fails, that is logged once and the usual one stays until a restart.
- Everything is drawn for 640 by 360 units. `Fit` centres that on bigger windows and shrinks it on smaller ones.
- `TextButton`, `TileButton` and `SignButton` are the wooden parts; they act when the mouse is let go. `[hud] lessMotion`, or Minecraft's distortion effects at zero, stops all movement.
- `WorldsMenu` and `NewGameMenu` (`newWorlds`) replace the list of worlds. Playing, renaming, remaking and deleting go through a hidden copy of the game's own list (`Usual`), so all its questions and backups stay.
- `Journal` (`newJournal`) replaces FTB Quests' window and the Custom NPCs quest log. `FirstSteps` and `StoryQuests` are the only classes that touch those mods. Players who edit quests still get FTB's window.
- `BookTabs` (`newTabs`): the leather straps above the inventory and the books. `NpcTabsMixin` stops Custom NPCs from adding its grey ones.
- `AllianceBook` (`newFactions`) replaces Custom NPCs' faction window and Recruits' faction menu. Recruits' factions are called alliances here. `Standings` and `Alliances` are the only classes that
  touch those mods. `BannerMaker` (1.36.0) is the page for starting an alliance and changing its name, banner and colours: Recruits' server takes any banner, so none has to be
  made at a loom. Recruits only compares names and banners with the last alliance in its list, the page with all of them. Each change costs the full price again, as in Recruits' own window. `world/BannerSymbols` adds nine banner symbols; their short
  names (`vatra_fire`) are saved in worlds, so never change them. Pictures and names: `ui-kit/generated/alliance_v1/to_mod.py` in the workspace. In Recruits a friendship counts for one side only, there are no invitations (only join
  requests), and a leader who leaves while nobody else is online deletes the alliance: the book doesn't allow that. A request sent while the leader is away is kept, but Recruits fails before telling the player, so the book remembers it.
- `SkillBook` (`newSkills`) replaces the screen of Pufferfish's Skills. Without a picked skill the right page tells how points are earned; learning asks once more. Each path's drawing and frame are `menus/paths/`, made by `ui-kit/generated/skill_pages_v1/pages.py` in the workspace. The Ukrainian line is the part of a skill's description whose key ends in `.uk`.
- `story/` puts Custom NPCs quests in order: quest line, quest, objective, task. The order is `customnpcs/storylines.json` in the world, written by the workshop's Story tab. One Custom NPCs quest is one objective, or a part of one when its tasks are of different kinds; parts start and finish together, and an objective can start by itself after the one before. Without the file, each folder of quests counts as one quest. The file is read again while the world runs.
  It doesn't pause the game, because rewards come from the server. `Book` draws the covers, pages, bookmarks and rows the books share.
- The art comes from the approved preview: `ui-kit/generated/menus_v1/mod_textures.py` writes `textures/gui/menus/`.
- **Pause menu** (`PauseMenu`): the title shown decides the pose (`menu/Stances`, numbers from the preview's `body.js`). The server sends the earned titles
  (`Network.TitleList`). `OtherMods` opens other mods' screens, directly or by counting one press of their key; without the mod its button is grey.
- **Settings** (`SettingsMenu`, pages in `SettingsPages`): the approved rows first, then buttons to every screen of the game and of Embeddium, Oculus, Distant Horizons,
  Xaero's Minimap and Simple Voice Chat. "All of Minecraft's settings" opens the usual screen. The quick choices are the four `Choice` lines; shadow levels are words of Complementary's own settings.
- **Main menu** (`MainMenu`): still a `TitleScreen`, because the camp and the crash question look for one. Multiplayer joins the address in `config/fancymenu/assets/server.txt`,
  Singleplayer opens FancyMenu's page `singleplayer`, the version comes from `config/vatra-version.txt`. `LastPlayed` remembers the last place in `vatra_last_world.txt`.

## Graphics choices and the speed test (1.37.0)

- **Choices:** Potato, Light, Balanced and Beautiful (`SettingsPages.CHOICES`) set view distance, how far the world is awake, creatures' distance, the horizon's length, detail and processor
  threads, and a whole quality level of Complementary's shaders (none on Potato, without shadows on Light). On a Steam Deck "Steam Deck" stands in Light's place (1.54.0): our edited Mellow shaders (`tools/mellow` in the pack), because Complementary is too slow there.
- **First start:** `FirstGraphics` picks one from the graphics card's name and the processor, once. `vatra_graphics.txt` in the game folder remembers it; delete it to let it pick again. It never picks Beautiful.
- **Speed test:** `SpeedTest` only runs when the game folder has a `vatra-speed-test.txt` and the world's folder starts with `dev-`. Each line is a round: `name: choice=light view=6 shader=LOW settle=20`
  (all keys are in the class; `pack=File.zip,OPTION=1,!OTHER` tries other shaders. The shader mod drops queued options if it's also told to reset, so check `Profile:` in the log). A round turns around, flies 160 blocks and looks at 60 creatures, then `vatra-speed-test.tsv` has the frames per second, the slowest 1 %, the longest wait, processor and memory.
  The game closes by itself afterwards. It changes the graphics settings and doesn't put them back.
- **The horizon's effects** (1.40.2): on Intel graphics (HP with a UHD 630, 1080p) Distant Horizons cost four fifths of the frame rate, but not for its distance: corner shadows, smoothing, blending, fog
  and textures are done for the whole screen. `OtherMods.horizonEffects` switches them off on Potato and Light. Potato keeps Minecraft's *fancy* graphics: with *fast* ones Better Foliage's leaf tufts become solid green panes. In the speed test `far=Group/setting/value,...` changes any of the horizon's graphics settings.
- **What it showed:** on a slow processor the horizon's six threads took nearly everything. One thread at half time made Potato about five times faster there.

## World rules (package `world`)
Settings: `serverconfig/vatracolonies-server.toml` in each world (put one in the pack's `defaultconfigs/` to change it for new worlds). Players get the server's values.
- **Spawners run out** (`BaseSpawnerMixin`). Each picks 5-7 waves on its first one, saves what's left in itself (`VatraWavesLeft`), ignores light and then breaks by itself in
  a puff of smoke. Until then it is half as hard as obsidian and survives explosions. `{VatraEndless:1b}` in a spawner's data leaves it as in vanilla, and a spawn egg fills
  it up again. Ice and Fire's dread spawner counts too, but keeps its flame and hardness. Valhelsia's special spawner has its own code and
  is already finite. Create's drills still break a burning spawner at normal speed.
- **Big trees take longer to fell** (`BreakTimes`): 0.48 hardness per log that would fall, never less than Dynamic Trees' own. With a stone axe a 210-log redwood takes 38 s
  (was 7.5), ordinary trees are unchanged. Only players are slowed: don't raise `maxTreeHardness` in Dynamic Trees' config, because foresters read that.
  Trunks thicker than a block also count by width (`thickTrunks`, 1.40.1): a giant fir takes a minute with an iron axe, less with Hutsul's skills. No tree is harder than `hardestTree`.
  The soil under it takes as long: digging it up fells the tree too.
  Worlds keep their old numbers in `serverconfig`, so changing a default only reaches them under a new name.
- **Thick trunks are no staircase** (`TrunkMixin`, 1.38.0): horses used to step up the slope and were thrown into the air.
- **No endless water** (`WorldRules`): sets `waterSourceConversion` to false at every start. A KubeJS script can't: its start event never ran for it.
- **Village chests are watched** (`VillageChests`). Chests the world filled inside a village count what a player takes (up to 4 of one item = one thing): a warning after 5,
  anger after 10, one forgotten every 10 minutes. Anger is the villagers' opinion of the player set to -175, so prices rise and guards attack for one to two game days.
- **Guards really defend villages** (`DefendVillageMixin`). Recruits' own check is the wrong way round and never found a villager. Hired soldiers stay out of it.
  `guardsWhenAngry` (4, 0 = off) calls more guards when a village has too few. Soldiers nobody hired can't hurt villagers: one stray hit used to turn them on the whole village.
- **Flight:** Ice and Fire's dragons, hippogryphs and amphitheres fly with weight while their owner rides them (`flight/`). `FlightModel` has the maths, without Minecraft; `tools/FlightSim.java` checks it. Numbers per creature in `serverconfig/vatracolonies-flight.toml`, camera and sound in `config/vatracolonies-flight-view.toml`.

## Camera (1.24.0)
Package `camera`: in third person the mouse turns only the camera, also with Epic Fight (`FreeCamera`, `FightInput`). Attacks turn the body to the camera, lock-on keeps its own
camera. On a horse the camera turns freely and the horse walks where the keys point; a drawn bow or loaded crossbow keeps the character facing the crosshair (1.38.0). The view slides between first and third person and skips the front view. Settings: `[camera]` in `vatracolonies-client.toml`.

## Fighters (1.27.0)
Package `fighters`: MineColonies' barbarians, pirates and drowned pirates fight with Epic Fight's moves. MineColonies still decides when they attack (`RaiderMeleeAIMixin`), the move has to
reach the target. Mummies, amazons and norsemen have bodies of their own and keep their plain attacks. Raiders' pictures are 64x32, so `FighterBodies` stretches the picture coordinates of Epic
Fight's old body. Its skeleton is read on use: on a server it loads after the common setup. `RecruitBodyMixin` gives recruits a player's body, `ClothesLayer` moves their clothes onto it.
`ItemBarMixin`: durability bars stay visible in chests with the Immersive Interfaces lid.

## Ordinary slabs from the architect's cutter
`world/PlainShapes.java`: where the game already has a slab, stairs, wall, fence or fence gate of a material, Domum Ornamentum's cutter gives that one instead of
its own look-alike (`ArchitectsCutterRecipeMixin`), and building plans use it too (`BlueprintMixin`). Found by name (`oak_planks` → `oak_slab`), so mods' blocks
are covered. Doors and trapdoors stay, because the cutter's look different. Placed blocks and items already in chests stay as they are.

## Crafting guide (1.30.0)

Package `guide`. A recipe book for every mod's recipes, opened from the pause menu, or with the book button at the crafting table and in the inventory.
It needs JEI, which collects the recipes; without JEI, or with `[menus] newCraftingGuide = false`, Minecraft's own book is used.

- `GuidePlugin` is found by JEI. `GuideIndex` sorts all items into ten groups (`Group`) a few milliseconds per frame, about 0.3 s in all, again whenever recipes
  change. The same thing in other materials, woods or colours is one entry; the name patterns for that are English.
- `GuideBook` draws the pages and is shared by `GuideScreen` (whole book) and `Beside` (next to the grid). Crafting recipes use our slots, all others JEI's own layout.
- "Put it in the grid" sends the recipe and how often. The server (`GridFill`) works everything out again and checks the Maister lock.
- JEI's list of all items is off until `[menus] itemWall`, or the switch in the settings, turns it on. JEI ignores its own switch when the key for it is
  unbound, as in Vatra, so `JeiListMixin` and `JeiBookmarksMixin` make off mean off. After updating JEI, check both.
- `WindowPictureMixin` moves the window's picture along with the window: the resource pack's shader always draws it in the middle.
- If the guide fails it is logged once ("guide menu failed") and stays off until the game restarts, with JEI's list back on.

## Citizens' food (1.39.0)
`citizens/Meals`: before house level 3 citizens eat any cooked food, also the same every day. From level 3 they want variety and proper dishes: MineColonies' own, or any food worth 8 points
that isn't in the tag `vatracolonies:plain_food`. MineColonies stores variety and number of good dishes the wrong way round, which made everyone refuse plain food; `CitizenFoodHandlerMixin` puts them right.

Hungry cooks (1.40.4): `EntityAIEatTaskMixin`. A cook who was hungry waited in the restaurant to be served by the cook. Without a free seat that wait never ended and the city starved.
Cooks now help themselves, and so does anyone who stood there for a minute.

## Carts (1.40.0)
- `hud/CartHint`: tells a rider near a cart to come closer or which key hitches it. The cart mod reaches 2 blocks.
- `carts/`: supply, hand and animal carts in the 13 woods of Biomes O' Plenty, 39 in all. The look is put together from the wood's own planks when the game loads. Icons, recipes and names: `tools/wood_carts.py`.

## Citizens in windows (1.38.0)
`CitizenWindows` tells `CitizenMoves` that a window is being drawn. The picture there has its own clock, and takes the direction the window sets as it is; both used to make it jitter.

## Dead bodies (1.46.3)
Corpse's "Transfer items" puts accessories back on first (`body/Accessories`, Curios): each takes a free slot that accepts it, the rest goes on as before.

## Statistics and the Almanac (1.49.0)
- `menus/StatsBook`: Minecraft's own statistics in plain words. Minecraft counts them on the server, so the book asks for them when it opens. A mod's own "..._one_cm" distances show up by themselves.
- `menus/Encyclopedia` (called Almanac in the game): one bookmark per `Part`. Creatures reads the pages of Alex's Mobs' animal dictionary from that mod's jar while the game runs, in the player's language. Fighting reads
  `assets/vatracolonies/encyclopedia/fighting.json` (weapon > kind > move: keys and Epic Fight animations); `MoveFilm` plays them with the player's own skin. Keys are shown as the player set them.
- To add a part: a value in `Part`, its list in `build()` and its page in `below()`. After updating Epic Fight, look at a few moves: an animation it renamed is left out.

## Villager Recruits 1.15 (1.50.0)
Needs Recruits 1.15.2 and faction connector 2.5.0. Its alliance windows were renamed (`FactionMainScreen`, `FactionEditScreen`). `soldiersLoadNoLand` (server config, on) switches its chunk loading off at every start, also in old worlds.

## Small shields (1.49.1)
`hud/SmallShields`: Epic Fight's other skills that have something to show (berserker, guard, revelation and all passive ones), beside `AbilityCharge`. Four in a row, then a second row. A skill of another mod that draws its own icon keeps it.
Art: `ui-kit/generated/ability_v1/small.py` in the workspace.

## Names of furniture, first moves, parties (1.48.0)
- `mixin/furniture`: Valhelsia's 17 colours of a chair shared one name, and builders sort materials by name, so they asked for the wrong one. Each has its own name now.
- `fighting/FirstMoves` teaches everybody Epic Fight's roll. `party/Parties.onAttack`: members and their animals can't hurt each other.

## Evenings at the tavern

From dusk (12000) some citizens go to the tavern instead of to bed, sit on its marked seats with a mug and go home at a random time before 17000. `[cities] tavernEvenings` in the world's server config is the share of the adults
(0.33, 0 = nobody). Guards, children, and sick, hurt, hungry or mourning citizens don't go; a raid sends everyone home. With three or more guests the client plays, one after another, every OGG in `assets/vatra/sounds/tavern/` of any
resource pack, quieter with distance, and Reactive Music steps back. Without recordings nobody sings. Code: `tavern/Evenings` (server), `tavern/TavernSongs` (client).

## Notice boards

With the mod Bountiful installed, its board opens our `NoticeBoard` window: pinned notes, "Take the job", and the player's own jobs below with "Hand in". Without the mod nothing of it is loaded. Off switch: `[menus] newNoticeBoard`.

## Steam Deck controls
`deck/` reads the Steam Deck's own buttons, sticks, trackpads and motion sensor from `/dev/hidraw*`, next to Steam, and plays them as the keys the
player has set. It only exists on a Steam Deck (`DeckHere`): elsewhere its mixins, events and settings file are never loaded. The button pictures
come from `tools/deck/glyphs.py`. To test without hands: start the game with `-Dvatra.deck.test=/tmp/vatra-pad` (a pipe) and use `tools/deck/pad.py`
and `tools/deck/touch.py`.
