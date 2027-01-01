# Factions: talk, stealth, rivals

**Talk.** Click people of a faction and they say something. Every click brings another sentence, and friends hear others than enemies do. With `standing.dialogue_goes_on = false` everybody keeps one sentence for life, as in 1.12.2. With a weapon or shield in your hand an enemy is not spoken to, so that you can use it. Traders open their window instead. A datapack can [add, change and remove](../datapack-reference.md#datanamespaceaw_dialoguenamejson) what they say.

**Stealth.** People of factions, and hired people as well, notice you up to their range, which is 35 blocks for most.

| You are | They notice you at |
|---|---|
| sneaking | half of it |
| invisible | a tenth, less without armor |
| behind something | three quarters, for instance if you shoot from there |

These multiply. Nobody goes for somebody he does not notice, not even when hit by him. But who is after you already is not shaken off by sneaking. The same decides who sees you at a chest that is not yours.

**Rivals.** Killing one of these pleases another faction, by 1 each time:

| Killed | Pleased |
|---|---|
| good · evil | each other |
| Norska · Icelord | each other |
| Wizardly · Witchbane | each other |
| Zimba · Kong | each other |
| gnomes · giants | each other |
| pirates | Empire |
| Empire | Buffloka |

If a hostile faction becomes peaceful by it, you are told.

**Archers** shoot from up to 60 blocks at whoever they have noticed, every two seconds or so. Walls, a shield or sneaking up help. `archer_range`, `mounted_archer_range` and `archer_spread` under `npcs` make them milder. Nobody hurts his own side: arrows and bad potions do nothing to comrades, nor to people of yours when you throw them.

**Casters** need a mod with spells: Iron's Spells 'n Spellbooks, or Spell Engine with a mod such as Wizards. Without one they throw potions.

**Commands** for operators: `/aw faction standing <player> <faction>` shows, with a number sets, with `add <number>` changes; `/aw faction set_all <player> <number>` sets all; `/aw faction list` names them.

All numbers and switches are under `stealth` and `standing` in `ancientwarfare-npc-server.toml`, see [Configuration](Configuration.md).
