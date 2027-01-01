# Ideas for after parity

Nothing here is worked on before the parity gate. Parity work is in [BACKLOG.md](BACKLOG.md).

| ID | Today | Idea | Gain | Risk, effort | State |
|---|---|---|---|---|---|
| X-01 | Commands with baton and orders as in 1.12.2 | Formations and commands of [Bannerhost](https://github.com/KuroNeko87/bannerhost) through a separate bridge mod | Large battles are easier to lead | Two mods that move the same people; medium | **our side done 2026-12-31**: `HiredOrders`. The bridge is a mod of its own. [More](#x-01-a-bridge-to-bannerhost) |
| X-02 | Three internal classes of Better Combat are named: the registry, a helper for reach, the settings | Work out reach from its public `WeaponAttributes`; ask its author for a public way to the other two. [List](better-combat.md) | A new version of it breaks less | small | with the next change of that code |
| X-03 | FTB mods are called by name | Their API, if their Maven can be used | A changed name fails when building, not when playing | small | open |
| X-04 | Tool upgrades of work sites save almost no energy, by a slip in 1.12.2 ([plan](plans/M3b.md)) | Let them save the 5 to 35 % that were meant | Upgrades are worth their price | Sites get faster; tiny | **done 2026-12-30**, approved by the owner. Decision 90; `legacy_efficiency` brings the old way back |
| X-05 | Stealing from a faction's chests costs nothing, and being seen at it only keeps them shut, as in 1.12.2 | Being caught, and stealing unseen, lower the standing with the faction. A setting of its own, off by default | Theft has a price | Balance; small | wanted by the owner 2027-01-01, after parity |
| X-06 | Building Markers stand for guards, traders, loot and encounters | Also for beds, places of work and rounds of guards | Buildings of datapacks come with people who live in them | small | open, was W-097 |
| X-07 | Pieces that vanilla places itself (jigsaw, `/place`) know markers, but no replacement rules, palettes or claiming | The same services as for buildings of this mod | Vanilla's way to build villages can be used fully | medium | open, was W-098 |

## X-01: a bridge to Bannerhost

Decided by the owner on 2026-12-30. On 2026-12-31 the bridge ran with alpha 12 and lacked only a public place for orders; the owner sent what it needs, and it was built as [`HiredOrders`](hired-people.md#orders-to-soldiers) and `HiredPeople.whereabouts`. Nothing in it names another mod.

**A mod of its own.** The bridge depends on the public interfaces of both. Neither Ancient Warfare nor Bannerhost depends on the other or names it.

**Already there, and enough as a foundation:** the permanent [identity of hired people](hired-people.md) and `HiredPeople`: who, where, whose, and who may command. These contracts stay as they are.

**Ancient Warfare alone decides about its people and their life:** hiring, packing, death, revival, ownership, saving. No counter of bodies and no calls for packing, death or forgetting are made for Bannerhost; an earlier version of this page planned them, and they are dropped.

**What the public interface for soldiers had to offer.** General, for any mod, not made for one:

| Requirement | Meaning | Is |
|---|---|---|
| Eligibility | Whether an NPC is a soldier that can be commanded this way | `isSoldier` |
| Supported orders | Which military orders he can carry out | `canAttack` |
| Acquisition and acceptance | Another mod asks for command over him and learns whether it got it | `give` |
| Status | What became of an order | `ask` |
| Suspension, revocation, release | Command can pause, be taken back, and be given back | A baton order, `end`, 100 ticks without a question |
| Rights | By the owner and permissions that exist, asked as `mayCommand` does today | `mayCommand`, by the caller |

**What must not change:** baton, written orders and the behaviour of 1.12.2. A new order with the baton by somebody who may give it takes back any command another mod has acquired.
