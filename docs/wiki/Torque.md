# Torque

Machines that work for you. A generator makes torque, shafts carry it, and a [work site](Work-Sites.md) or a research bench uses it in place of a worker.

## In five minutes

1. Place a **stirling generator** and put coal in it.
2. It gives its torque at the front, where the black gear is. Put **shafts** there; they point where you look, and into the floor or ceiling if you click on one.
3. Let the last shaft end at a farm, a quarry or a research bench. Any side will do.

A hammer turns a machine around the side you hit. Click a machine with an empty hand to see what it holds, takes in, gives and loses in a tick.

## Machines

| | Does | Research |
|---|---|---|
| Hand Cranked Generator | 50 for each blow with a hammer in work mode, or from a worker with a hammer. Holds 150 | The Wheel |
| Windmill Controller | In front of the middle of sails. 1 a tick for each block they are high | The Wheel |
| Windmill Blade | Sails: a square of 5×5, 7×7, 9×9 or more, one block thick, without a hole | The Wheel |
| Waterwheel Generator | 1 a tick. The wheel hangs behind it and needs three by two blocks of air, with three blocks of water below. A waterfall on one side works as well: water beside and below the wheel, air on the other side | Theory of Gravity |
| Stirling Generator | 1 a tick from whatever burns in a furnace. Holds 1600. Hoppers fill it | Machinery |
| Torque Shaft | Carries torque from the back to the front | |
| Torque Junction | Takes it in on five sides, gives it at the front | |
| Torque Distributor | Takes it in at the back, gives it on five sides, more to those that hold less | |
| Flywheel Controller | On top of a flywheel. Passes torque on, stores what is left over, gives it back when too little comes. A redstone signal into the controller holds everything back | |
| Flywheel Energy Storage | One block wide or 3×3, and any height, all of one kind. The energy sits in the lowest block in the middle: break that one and it is gone. It stays if you build on | |

What a windmill makes beyond 32 a tick is lost, because its controller passes on no more.

## Light, medium, heavy

| | Light | Medium | Heavy |
|---|---|---|---|
| Research | The Wheel; flywheels: Theory of Gravity | the same, with iron | Mass Production, with steel |
| Passes on in a tick | 32 | 192 | 1024 |
| Loses in a tick | 0.01 % | 0.005 % | 0.001 % |
| A flywheel stores, for each block | 9,600 | 14,400 | 24,000 |

A line is as strong as its weakest part.

## What work needs

A work site uses 50 for most things it does and stores 150, so a stirling generator does about one thing every two and a half seconds, as much as a worker without experience. A research bench stores 1600.

## Machines of other mods

10 Forge Energy are 1 torque. Cables may bring energy to the back of a shaft or to any side of a work site, and take it from the front of a shaft or generator. Machines of this mod push; nobody can pull energy out of them. Nothing is won or lost on the way. `forge_energy_per_torque` changes the rate, and 0 cuts the connection.

### Create

With Create there is a **shaft coupling**. A shaft of Create goes in at its back, and torque comes out at its front, into a shaft or any other machine of this mod.

It uses 8 stress for each turn a minute. 256 stress are 1 torque a tick, so a small water wheel of Create is worth one of ours, and 256 turns a minute give 8. `stress_per_torque` changes the rate. What no machine takes is gone. There is no way back from torque to Create.

Funnels, chutes and arms of Create reach into work sites, warehouse interfaces, mailboxes and automatic crafting tables like into any container.

## Settings

Under `torque` in `ancientwarfare-automation-server.toml`, see [Configuration](Configuration.md). `torque_animations = false` in `ancientwarfare-automation-client.toml` lets machines stand still, for slow computers.
