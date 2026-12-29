# Making and sharing buildings

Needs creative mode and operator level 2 (`authoring.permission_level` in `ancientwarfare-structure-server.toml`).

1. Build it in the world.
2. Take the **Structure Scanner**. Click one corner block, then the opposite corner. A white outline shows the selection.
3. Stand in front of the entrance, face the building and click the ground in the doorway. The green box is where a visitor stands. The small box shows which way is out. The height of the green box is the building's ground level.
4. Optional: put **Building Markers** inside. A marker above a chest or barrel gives it a loot table. A marker anywhere else can spawn a creature or NPC by ID, with a faction and a count. Markers become the real thing once, when an exported building is placed, and then remove themselves.
5. Right-click with the scanner. Give it a name such as `mytown:watchtower`, tick what you want, press **Check**, then **Export**.
6. Copy the folder `aw_exports/mytown` from the game folder into a world's `datapacks` folder and run `/reload`. That folder is the whole pack and can be shared as it is.

To start over, sneak and right-click with the scanner.

## Previewing, placing, undoing

The **Structure Builder** lists every building and every vanilla, modded or datapack structure. Pick one, click a block to see it there, turn, mirror or move it in the screen, then press **Place** (or sneak and right-click). **Undo** takes back up to five placements. It leaves alone every place where something was built or stored since. Undo history ends when the server stops.

The preview does not draw chests, banners, signs or fluids. They are still placed.

## What an export leaves out

Always: players, dropped items, projectiles, commands in command blocks, owners, UUIDs and locks. Items in containers are left out unless **Container contents** is ticked, and always if the container has an owner or lock. Everything left out is listed on the screen.

**Vanilla only** refuses anything from a mod and writes one plain structure file without an Ancient Warfare definition. Markers become vanilla data structure blocks.

Anything longer than 48 blocks in any direction is cut into 48-block pieces automatically, up to `authoring.max_volume` (4 million blocks).

## Commands

| Command | |
|---|---|
| `/aw structure list` | Counts, and the first 20 buildings |
| `/aw structure validate <id>` | What would be replaced, left out or missing with the current mods |
| `/aw structure materials <id>` | Item cost, and blocks that have none |
| `/aw structure preview <id> <pos>` | Show it to yourself |
| `/aw structure place <id> <pos> [rotation] [mirror]` | The entrance lands on `pos` |
| `/aw structure undo` | |
| `/aw structure export` | Export the held scanner's selection |
| `/aw structure convert <namespace> [overwrite]` | Convert 1.12.2 `.aws` files from `aw_exports/legacy_input` (operator level 4) |

## Not in this version

- Survival construction. The `construction` setting is saved, and the cost can be calculated, but no block or worker builds yet.
- World generation. Converted templates keep their old settings under `worldgen`, unused.
- Gates, beds and guard posts as marker kinds. They come with the NPC and structure modules.
- Moving the corners from the screen. Select again instead.
