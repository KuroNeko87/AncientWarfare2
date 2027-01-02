# Siege engines, carts and boats

21 kinds, each in five materials: catapults, ballistae, cannons and trebuchets on a stand, on wheels or with a turret, the hwacha, the giant trebuchet, the battering ram, the chest cart, and boats that carry a ballista, a catapult or chests.

Better material means more health and accuracy. What else differs is under *Stats* in the window of the vehicle.

## The first catapult

1. Research *Siege Warfare*. The recipes are made at the engineering station, and **many take several things from one place of the grid.** JEI shows how many, and fills the grid.
2. Put it down. It has to be set up for five seconds.
3. **Sneak and click** to open it: ammunition, upgrades, armor, and storage if it has any.
4. **Click** to sit down. Sneak to get off.
5. Look where the shot should go. The weapon follows your look; a red line shows the way of the shot. Press space.

To take it along, press *Pack up* in the window. The item remembers what is left of its health; what was inside lies beside it.

## Keys while you drive

| | |
|---|---|
| W A S D | Drive and turn |
| Space | Fire |
| C | Let the weapon follow your look, or aim with the keys |
| R, F | Higher or lower; for catapults, trebuchets and the hwacha: farther or nearer |
| Z, X | Turret to the left or right |
| G, T | The next or previous kind of ammunition |
| V | Choose from all that is loaded |

They count only while you drive, and then whatever else lies on the same key does nothing. All can be changed in the controls.

## Good to know

- **Stands do not drive,** but they turn. Without a turret the whole engine has to turn towards the enemy.
- **Ballistae and cannons** shoot flat, **catapults and trebuchets** always throw at the same angle and change the power. Trebuchets cannot hit what is near.
- **Shots heavier than an engine was built for** fly less far. What is heavy is written in the stats.
- **Accuracy:** the less, the more a shot strays. A shot of ten pebbles strays ten times.
- **The battering ram** needs no ammunition. It hits what is in the red box in front of it, breaks blocks by chance and gates for sure, if slowly.
- **Armor** makes an engine heavier and slower. Explosions hurt an engine more often than other blows.
- **Nobody owns an engine.** Whoever sits on it uses it, and anybody can pack it up. Leave it in claimed land.

## Siege engineers

Hire one with a contract made of gold ingots, a food bundle and a torsion unit. He needs food like a worker.

- He looks for a free engine within 30 blocks, sits down and shoots at enemies up to 120 blocks away. He does not drive and does not fight with his hands.
- **Command baton, attack:** a block or a creature he shall shoot at, until you clear the command.
- **Move, follow, guard, or nothing to eat:** he gets off. He comes back when that is over.
- He uses the ammunition you load. `owned_soldiers_use_ammo = false` gives him as much as he wants.

Those of the factions never run out, and their shots pass their own people without harm. Explosions hurt everybody.

## On a server

Shots, rams, fire, lava and wheels change only blocks that whoever drives may change. Claims of FTB Chunks and Open Parties and Claims, spawn protection and, for people who are no players, the game rule `mobGriefing` are asked each time. An engineer counts as his owner, and hurts other players and their people only where players may fight.

`ancientwarfare-vehicle-server.toml` has the rest, see [Configuration](Configuration.md): whether shots break blocks or leave fire at all, whether rams break blocks, how long setting up takes, and whether catapults calculate as in 1.12.2, where they mostly fell short.

Every number of a vehicle, its materials, upgrades and ammunition is in a file that a datapack can change: [the reference](../datapack-reference.md#siege-engines).
