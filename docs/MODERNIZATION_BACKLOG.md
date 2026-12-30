# Ideas for after parity

Nothing here is worked on before the parity gate. Parity work is in [BACKLOG.md](BACKLOG.md).

| ID | Today | Idea | Gain | Risk, effort | State |
|---|---|---|---|---|---|
| X-01 | Commands with baton and orders as in 1.12.2 | Formations and commands of [Bannerhost](https://github.com/KuroNeko87/bannerhost) through its coming interface, as an option | Large battles are easier to lead | Two mods that move the same people; medium | waits for the finished interface and for parity. [Places in our code](#x-01-where-bannerhost-will-connect) |
| X-02 | Three internal classes of Better Combat are named: the registry, a helper for reach, the settings | Work out reach from its public `WeaponAttributes`; ask its author for a public way to the other two. [List](better-combat.md) | A new version of it breaks less | small | with the next change of that code |
| X-03 | FTB mods are called by name | Their API, if their Maven can be used | A changed name fails when building, not when playing | small | open |
| X-04 | Tool upgrades of work sites save almost no energy, by a slip in 1.12.2 ([plan](plans/M3b.md)) | Let them save the 5 to 35 % that were meant | Upgrades are worth their price | Sites get faster; tiny | **done 2026-12-30**, approved by the owner. Decision 90; `legacy_efficiency` brings the old way back |

## X-01: where Bannerhost will connect

Nothing of this exists yet, and no code waits for it. The ground is laid: people have an [identity of their own](hired-people.md), and `HiredPeople` answers who, where and whose. The interface is a draft of Bannerhost ([integration](https://github.com/KuroNeko87/bannerhost/blob/feature/public-command-api/docs/api/ANCIENT_WARFARE_INTEGRATION.md), [life of a unit](https://github.com/KuroNeko87/bannerhost/blob/feature/public-command-api/docs/api/UNIT_IDENTITY.md)) and may change.

| Place | What it needs |
|---|---|
| `HiredNpc`, beside `person` | A number `incarnation`, saved the same way. Both together are Bannerhost's ticket |
| `HiredNpc.packUp()` | One call before `portrait()` |
| `HiredNpc.dropAllDeathLoot` | One call before `hall.mourn`, only if there is a town hall |
| `TownHallBlockEntity.forget()`, and `mourn()` when the oldest entry goes | Say that the person is lost |
| `HiredNpc`, `HiredGoals` | A temporary order with a goal of its own, after food, hunger and fighting. The baton and `follow()` clear it |
| A new class | The adapter, loaded only if Bannerhost is installed |

Bannerhost refuses copies by its own rules too. Ours make somebody new out of them first, so both agree.
