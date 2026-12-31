# Who a hired NPC is

Every soldier, worker and priest is a **person** with a UUID of their own, called `person`. The entity is only the **body** of the moment. 1.12.2 had no such thing: whatever remembered somebody lost them when they were packed up or revived. This is an addition, asked for by the owner, and the ground for work sites and for other mods.

## What stays and what changes

| | `person` | UUID of the entity |
|---|---|---|
| Chunk goes to sleep and wakes, server restarts, another dimension | same | same |
| Packed into a contract and unpacked | same | **new** |
| Died and revived at a town hall | same | **new** |
| New owner, new name, other equipment or level | same | same |
| Contract opened while the person is in the world already (a copy) | **new** | new |
| Placed with a building or by a spawner | **new** each time | new |

Level, equipment, food and everything else stay with the person: in the entity, the contract or the list of the town hall. Nothing of it is kept a second time.

## Rules

1. The identity is made when somebody enters the world without one, on the server. Once in the world it cannot be changed, not even with `/data`.
2. A new body never takes the entity UUID of an old one. Minecraft refuses a second entity with the same UUID, so somebody revived while the old body still falls over would not appear.
3. Being the same person gives nobody a right. Who may command is asked at each command, by the present owner and the teams ([faction-integrations.md](faction-integrations.md)).
4. With a new owner, the order in hand, following, the place for food and the town hall of the last owner are gone. What the person carries stays, papers included. Batons cannot be reached, so they are checked when used.
5. Nobody is removed and no contract is used up because of an identity.
6. No chunk is loaded to look for somebody.

## Copies

The world remembers for each person which body they live in, also while that place is asleep (`data/ancientwarfare_people.dat`, two UUIDs for each living person, written with the world, and for those without a body why, as far as known). If a contract is opened and its person has a body, a new person comes out, with the same skills, and the player is told.

If something else copies an entity with all its data, such as a structure block, both stay. The body known to the world is the one that is found, by batons too. If it is asleep, the other one is found until it wakes. The log names both. Pack the wrong one up and open the contract: then it is somebody of their own.

**Limits.** Somebody from an older world is known once their place has been loaded with this version. If the server crashes between two saves, the list may be a step behind the chunks and players: then somebody can come out of a contract as a new person. Skills and belongings are not touched by that, but batons and assignments have to be given again. A copy of a contract whose person has died or is packed up is not noticed, because nobody is there twice.

## The baton

The group holds persons, with their names for the list. Somebody who is packed up, fallen, asleep or in another dimension stays in it, counts towards the 64, and is not commanded. The command **Show the group** opens the list. It says who is here and who is not, removes single people, also lost ones, and clears the group.

## Older worlds

Whoever is loaded from a world without persons takes the UUID of the present body as `person`. Batons of that time remember exactly this UUID. So they stay right without being touched, also if somebody is packed up, dies or is revived before the baton is used. Contracts and town hall entries get a person when somebody comes out.

**Cannot be repaired:** somebody who was *already* packed up or fallen when the world was updated. Neither the contract nor the town hall wrote down which body it was. They keep everything else and have to be added to the group again; the old entry can be removed in the list.

## For other mods

The package `net.shadowmage.ancientwarfare.npc.api` is meant for others, and what is in it stays as it is. `HiredPeople` says who somebody is, `HiredOrders` [gives orders to soldiers](#orders-to-soldiers), `FactionPeople` and `OtherPeople` say [who is friend and who is foe](#friend-and-foe). `Access` in `core.access` [knows teams and land](faction-integrations.md#for-other-mods).

| Method | Answer |
|---|---|
| `personOf(Entity)` | The person, also on the client |
| `personIn(ItemStack)` | Who is packed up in a contract |
| `find(MinecraftServer, UUID)` | The loaded body in any dimension |
| `ownerOf(Entity)` | The present owner |
| `mayCommand(Entity, Player)` | Whether that player may give orders now. False if it cannot be found out |
| `whereabouts(MinecraftServer, UUID)` | `LOADED`, `ASLEEP` (in the world, not loaded), `PACKED`, `FALLEN` (a priest can bring them back), `DEAD`, `UNKNOWN`. The last also for everybody packed up or dead before alpha 13. Nobody follows a contract: `PACKED` stays, even if it burns |

Remember the person, ask for the body when needed, ask `mayCommand` each time.

### Friend and foe

| Question | Ask |
|---|---|
| Whose hired NPC is that? | `HiredPeople.ownerOf(Entity)` |
| Are two players friends? | `Access.relation(server, Owner, Owner)` |
| May this player's people hurt somebody there? | `Access.allows(level, pos, Owner, Action.FIGHT_PLAYERS)` |
| Is that one of a faction? | `FactionPeople.factionOf(Entity)`, such as `empire` |
| Is he an enemy of the player? | `FactionPeople.hostile(Entity, UUID)`: standing below 0, or after him for a deed. Also traders and others who do not fight. The player may be offline |

**Creatures of your mod that serve players** and are not Minecraft's `OwnableEntity`:

```java
OtherPeople.register("mymod", entity -> entity instanceof MySoldier s ? s.owner() : null);
```

Then factions meet them like the player they serve, and a blow or a kill of theirs is his. Hired soldiers and medics treat them like the hired people of that player: friends are spared and healed, strangers are fought by the rules for fights between players (`attack_strangers`, PvP, claims). The same name replaces, null removes. If the function throws, the creature is nobody's, and the log says so once.

Pets of players are as before: hired people know their owner, factions do not care.

### Orders to soldiers

`HiredOrders`, server thread only. For anything that leads troops: formations, a map, a script.

```java
UUID id = UUID.randomUUID();
if (HiredPeople.mayCommand(soldier, player)) {
    HiredOrders.give(soldier, new HiredOrders.Task(id, player.getUUID(), null, null, false)); // follow the player
}
// at least every 100 ticks:
switch (HiredOrders.ask(soldier, id)) {
    case ON_IT, OWN_NEEDS_FIRST -> HiredOrders.place(soldier, id, placeInTheRanks, false);
    case OTHER_TASK, REFUSED, DONE -> forget(soldier);
}
```

| Method | |
|---|---|
| `isSoldier(Entity)` | Living hired soldiers of every trade. Not workers, priests, people of factions |
| `canAttack(Entity)` | Whether he takes attacks. Not while he holds the tools of a medic |
| `give(Entity, Task)` | Follow a player, stay at a post, or attack one enemy |
| `ask(Entity, UUID)` | How it stands |
| `place(Entity, UUID, Vec3, boolean)` | Where he stands instead of beside the player or on the post. `stay`: he does not run after enemies, and goes to his place before he shoots, also when it moves |
| `end(Entity, UUID)` | He is free |

1. **The last word counts.** A new task, an order to go or attack with the baton, or a player he shall follow takes the place of what was before, whoever gave it. Then `ask` answers `OTHER_TASK`. Setting his home or his food is no such order, nor is one he refuses.
2. **Old messages do nothing.** `ask`, `place` and `end` name their task. If he has another one, nothing happens.
3. **It ends by itself** when nobody has asked for 100 ticks.
4. **It is not saved** and belongs to the body: gone after loading, packing, death, another dimension and a new owner.
5. **Rights are the caller's business.** `give` does not know who is behind it. Ask `mayCommand` first, every time.
6. **Food comes first.** `OWN_NEEDS_FIRST` until he has eaten; the task stays. Soldiers do not sleep, and heal while they do other things. Medics go to the wounded before they go back to their place.
7. `REFUSED`: no soldier, an enemy who is not there or whom he must not harm, a post in another dimension. He keeps what he had. If peace is made later, `ask` says it.
8. **A written patrol rests** and goes on afterwards. An alarm of the town hall does not call him away.
9. `atOnce`: he leaves the present fight and does not begin another until he has arrived. Otherwise he fights first. With an attack: this enemy now, and again if another one draws him away; otherwise after the present one.

10. **Not too far.** Following or at a post he leaves enemies alone who are more than 24 blocks from the player, the post or his place, and lets go of one who gets there (`hired.outside_task_range`, 0: no limit). Until he has been there once, he also takes on enemies that near to the way he has come. An attack and the baton have no limit.
11. **As near as he gets.** If he cannot reach his place he stops nearby, tries again ever more seldom, and an archer shoots from there. Near his place a height that is wrong by a block does not matter.

Following and staying are never `DONE`; an attack is when the enemy is dead or gone. If the player to follow is elsewhere, he waits.

In saved data: `person` in the entity, in the component `ancientwarfarenpc:npc_portrait` of a contract and in `portrait` of a town hall's `deathNotices`. In `ancientwarfarenpc:baton_group` a list of `{person, name}`; a plain UUID is read as well.

## Cases

| # | Case | Test in `PersonGameTests` |
|---|---|---|
| I1, I2 | All three kinds; packed and unpacked five times | `packingKeepsThePerson` |
| I3, I4 | Fallen and revived three times, the old body still there; the baton afterwards | `revivalKeepsThePerson` |
| I5, I6 | The absent stay in the group, count, and can be removed | `groupsRememberTheAbsent` |
| I7 | People lost for good can be removed | `theLostCanBeRemoved` |
| I8, I9 | A new owner, by contract and without; old baton and old window | `soldPeopleListenToTheNewOwner` |
| I10, I11 | Copied contract, three times; while the first one is asleep | `copiesArePeopleOfTheirOwn` |
| I12 | Two bodies with one identity | `twinsDoNotPushEachOtherOut` |
| I13 | No room; turned away at the last moment | `contractsAreNeverUsedUpInVain` |
| I14 | Two players, one person | `twoPlayersOnePerson` |
| I15 | To the Nether and back | `journeysKeepThePerson` |
| I16 | Saved, sent, edited | `savingKeepsThePerson` |
| I17 | Entity, baton, contract and town hall of an older world | `oldWorldsGetPersons` |
| I18 | Public class; buildings | `otherMobsHaveNoPerson` |
| O1 | Who takes tasks; medics; a post in another dimension; a task with two aims | `onlySoldiersTakeTasks` in `OrdersGameTests` |
| O2, O3 | Baton, player and tasks in quick alternation; refused orders; old messages | `theLastWordCounts` in `OrdersGameTests` |
| O4 | Asked, and not asked for 100 ticks | `tasksNobodyAsksAboutEnd` in `OrdersGameTests` |
| O5 | Post, places beside it, moving places | `placesInTheRanks` in `OrdersGameTests` |
| O6 | Hungry with a task | `theHungryEatFirst` in `OrdersGameTests` |
| O7 | Leaving a fight, and not | `atOnceLeavesTheFight` in `OrdersGameTests` |
| O8 | The enemy named, drawn away, enemy gone, end | `attacksWhoItIsTold` in `OrdersGameTests` |
| O9 | A written patrol before and after | `patrolsRest` in `OrdersGameTests` |
| O12 | An archer with a place to keep, which moves, and an enemy | `archersKeepTheirPlace` in `OrdersGameTests` |
| O13 | A place between blocks, and one inside a wall | `nobodySearchesForEver` in `OrdersGameTests` |
| O14 | How far from the post, the player, the way; attack and baton | `nobodyRunsTooFar` in `OrdersGameTests` |
| O11 | Asked while the body leaves | `packedFromTheFirstMoment` in `OrdersGameTests` |
| F1 | What a faction thinks: below 0, at 0, changed, for a deed, player offline | `whatAFactionThinks` in `FriendOrFoeGameTests` |
| F2, F3 | A faction and a servant of a player: both fight, peace ends it, blow and kill count for the player | `factionsMeetServants` in `FriendOrFoeGameTests` |
| F4 | A medic and wounded servants of his master and of a stranger | `medicsHealServants` in `FriendOrFoeGameTests` |
| F5 | Servants of one's own, strangers and allies; without PvP | `strangersAndFriends` in `FriendOrFoeGameTests` |
| F6 | A function that throws; replaced; removed | `brokenFunctionsHarmNobody` in `FriendOrFoeGameTests` |
| O10, O11 | Packed, sold, fallen, saved; whereabouts | `tasksBelongToTheBody` in `OrdersGameTests` |
| | Real server stopped and started: asleep, packed up, fallen, copied contract | `V3-restart` of the verify script |
