# Teams, claims and who may do what

For server owners. Whatever people, machines and construction sites of this mod do to the world, they do in the name of a player, who may be offline. Two questions are asked each time, and never remembered:

1. **Do these two players belong together?** Decides who may command, dress and pack up somebody's people, use a player's gate, town hall or captured building, and who is attacked.
2. **May this player do that there?** Decides whether their people may open a chest, lie down in a bed or, later, harvest and build.

What factions of NPCs think of a player has no part in either.

## Who belongs together

| Relation | From | May command | Is attacked by soldiers |
|---|---|---|---|
| The owner | | Yes | No |
| Team | `/team`; FTB Teams: member, officer, owner; Open Parties and Claims: same party | Yes | No |
| Ally | FTB Teams: allies of the owner's party; Open Parties and Claims: allied parties | No | No |
| Nobody | | No | Yes, unless `attack_strangers` is off |
| Unknown | A provider failed or is not ready | No | No |

An ally is whom the *owner's* side has declared one. Several providers together: the closest relation counts.

## Whose land it is

| Provider | Rule |
|---|---|
| FTB Chunks | The claim's own settings for block interaction and block editing, for the owner of the NPC: public, allies or private. `no_wilderness`, `disable_protection` and the whitelist tags are followed. An operator's bypass is for that operator, not for the people he owns |
| Open Parties and Claims | `hasChunkAccess` for the owner |
| Spawn protection | Only who may build there may have it done |

Every provider has to agree. One that cannot answer does not agree. An NPC without an owner touches nothing.

**Fights between players**, also by their people, happen only if the server allows PvP and the land where the victim stands does.

## Switches

`ancientwarfare-core-server.toml`, section `integrations`. Each is `AUTO` (used if the mod is there), `ON` (the same, and a missing mod is an error in the log) or `OFF`.

| Key | Mod | OFF means |
|---|---|---|
| `scoreboard_teams` | Minecraft | `/team` gives no rights |
| `ftb_teams`, `open_parties` | FTB Teams, Open Parties and Claims | Its teams give no rights |
| `ftb_chunks`, `open_claims` | FTB Chunks, Open Parties and Claims | **People and machines touch no block at all** while the mod is installed. Otherwise switching off would open every claim |
| `better_combat` | Better Combat | NPCs fight without its animations and reach |
| `irons_spells` | Iron's Spells 'n Spellbooks | Nobody casts its spells |
| `spell_engine` | Spell Engine and mods built on it, such as Wizards. Used where Iron's Spells has none | Nobody casts its spells |
| `lootr` | Lootr | Chests are not handed over, and `per_player = AUTO` means no |

## Why was that refused?

- `/aw compat integrations` lists all of them: working, absent, switched off, or failed with the reason.
- `/aw compat access <owner> player <other>` says what each provider thinks of two players.
- `/aw compat access <owner> block <x y z>` says for each kind of action who agrees and who does not.

All three need permission level 2 and work for players who are offline.

## For other mods

`Access.register(name, Teams)` and `Access.register(name, Claims)` in `net.shadowmage.ancientwarfare.core.access` add a provider. An exception in it counts as "unknown".

These two answer, and their names and meaning stay as they are, like `register`, `Owner`, `Relation`, `Verdict` and `Action`:

| Method | Answer |
|---|---|
| `Access.relation(MinecraftServer, Owner, Owner)` | `SAME`, `TEAM`, `ALLY`, `NONE`, or `UNKNOWN` if somebody who should know could not say. Never take `UNKNOWN` for an enemy |
| `Access.allows(ServerLevel, BlockPos, Owner, Action)` | Whether people of that owner may do that there. False if it cannot be found out |

Server thread only. Ask each time: teams change. `Owner` wants the player's name too, because teams of the scoreboard know nothing else. What factions think has its own place: [friend and foe](hired-people.md#friend-and-foe).

## Tested

FTB Teams 2001.3.2 with FTB Chunks 2001.3.8, and Open Parties and Claims 0.34.1, alone and together, on a dedicated server: `AccessGameTests`. All players were stand-ins on the server.
