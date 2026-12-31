# Ideas for after parity

Nothing here is worked on before the parity gate. Parity work is in [BACKLOG.md](BACKLOG.md).

| ID | Today | Idea | Gain | Risk, effort | State |
|---|---|---|---|---|---|
| X-01 | Commands with baton and orders as in 1.12.2 | Formations and commands of [Bannerhost](https://github.com/KuroNeko87/bannerhost) through a separate bridge mod | Large battles are easier to lead | Two mods that move the same people; medium | waits for Bannerhost's tested interface and for parity. [Requirements](#x-01-a-bridge-to-bannerhost) |
| X-02 | Three internal classes of Better Combat are named: the registry, a helper for reach, the settings | Work out reach from its public `WeaponAttributes`; ask its author for a public way to the other two. [List](better-combat.md) | A new version of it breaks less | small | with the next change of that code |
| X-03 | FTB mods are called by name | Their API, if their Maven can be used | A changed name fails when building, not when playing | small | open |
| X-04 | Tool upgrades of work sites save almost no energy, by a slip in 1.12.2 ([plan](plans/M3b.md)) | Let them save the 5 to 35 % that were meant | Upgrades are worth their price | Sites get faster; tiny | **done 2026-12-30**, approved by the owner. Decision 90; `legacy_efficiency` brings the old way back |

## X-01: a bridge to Bannerhost

Decided by the owner on 2026-12-30, after the public interface of Bannerhost was revised and approved. **Nothing of this is built, and nothing in the code waits for it.** Work begins when the parts of Bannerhost's interface it needs are implemented and tested, and after parity.

**A mod of its own.** The bridge depends on the public interfaces of both. Neither Ancient Warfare nor Bannerhost depends on the other or names it.

**Already there, and enough as a foundation:** the permanent [identity of hired people](hired-people.md) and `HiredPeople`: who, where, whose, and who may command. These contracts stay as they are.

**Ancient Warfare alone decides about its people and their life:** hiring, packing, death, revival, ownership, saving. No counter of bodies and no calls for packing, death or forgetting are made for Bannerhost; an earlier version of this page planned them, and they are dropped.

**What a later public interface for soldiers has to offer.** General, for any mod, not made for one:

| Requirement | Meaning |
|---|---|
| Eligibility | Whether an NPC is a soldier that can be commanded this way |
| Supported orders | Which military orders he can carry out |
| Acquisition and acceptance | Another mod asks for command over him and learns whether it got it |
| Status | What became of an order |
| Suspension, revocation, release | Command can pause, be taken back, and be given back |
| Rights | By the owner and permissions that exist, asked as `mayCommand` does today |

**What must not change:** baton, written orders and the behaviour of 1.12.2. A new order with the baton by somebody who may give it takes back any command another mod has acquired.

How this is built is decided then, not now.
