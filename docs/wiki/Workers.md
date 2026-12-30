# Workers

A worker brings energy to a [work site](Work-Sites.md), and the site does the work. What a worker holds in the hand is his trade.

| In the hand | Trade | Works at |
|---|---|---|
| Hoe | Farmer | Crop farm, fruit farm, animal farm, fish farm |
| Axe | Lumberjack | Tree farm |
| Quill | Researcher | Research station with a research book in it |
| Pickaxe | Miner | Quarry |
| Hammer | Craftsman | Automatic crafting (not there yet) |

## The first worker

1. Click the ground with a worker's contract. Whoever does that is the employer.
2. Click the worker and give him a tool.
3. Give him food: click him with it, or put food into a town hall nearby.
4. That is all. He looks every ten seconds for the nearest site within 40 blocks, 20 up and down, that belongs to you or your team, fits his tool and needs energy.

He does not work while he is hungry, at night, after getting wet until the rain is over, or while a town hall sounds the alarm. Give him a home with a bed.

Where there is no day and night, as in the Nether and the End, he works without sleep. In the Twilight Forest he keeps the hours of the overworld. `dimensions_by_the_clock` in `ancientwarfare-npc-server.toml` lists such places.

## Work orders

Made at the engineering station from gray dye, paper and planks, one below the other. Needs the research *Leadership*.

- **Click a work site** to write it down. Up to eight.
- **Click the air** to read the order, change the sequence and remove places.
- **Sneak and click** to wipe it.
- Put it into the order slot in the worker's window. He then goes only where the order says.

| Button | |
|---|---|
| Next: in turn | He goes to the next place when there is nothing to do |
| Next: where needed | He goes to the first place in the list that needs somebody |
| Next: by time | He stays at each place for the minutes beside it |
| By day / By night | At night he works, and sleeps by day |

The order stays with the person: it is still there after he was packed up into a contract, or revived.

## How much he gets done

Every 2.5 seconds a worker hands over 50 units of energy times his effectiveness, and gains 1 experience.

> effectiveness = 1 + 0.05 for each level + 0.05 times the speed of his tool

| | New, stone tool (4) | New, iron (6) | Level 10, diamond (8) |
|---|---|---|---|
| Effectiveness | 1.2 | 1.3 | 1.9 |
| Energy a minute | 1,440 | 1,560 | 2,280 |

Settings: `hired.work_ticks`, `experience.xp_per_work` and `work.energy_per_work_unit`, see [Configuration](Configuration.md).
