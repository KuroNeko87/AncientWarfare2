# Better Combat: what we use and what we do not ship

Looked at on 2026-12-30: Better Combat 2.4.0 and playerAnimator 2.0.4 for Minecraft 1.21.1, and the jar of alpha 9. This describes facts for the review W-111. It is not legal advice.

## The relationship

| | |
|---|---|
| Needed to play | No. Without it NPCs strike as in 1.12.2. All game tests run without it (T-30), and with it (T-31) |
| Needed to build | Yes, as `compileOnly` from Modrinth's Maven. Gradle fetches it; it is not in the repository |
| Installed by | The player, separately |
| Where our code touches it | Two classes, `npc.combat.BetterCombatWeapons` and `npc.client.KeyframeAnimator`. They are loaded only if the mod is there. If a version does not fit, they switch themselves off and say so in the log |
| Who wrote that code | KuroNeko87, for [Bannerhost](https://github.com/KuroNeko87/bannerhost), GPL-3.0-only; adapted here |
| What it does | Reads what Better Combat knows about a weapon and plays the animation it names. Choosing targets, timing, hits, damage and shields of NPCs are our own code. Its attack code is not called, and none of its classes is changed or mixed into |
| Our data for it | 28 files in `weapon_attributes`. Each names one of its presets as parent, sets the added reach to 0 and in 7 cases a category. No preset is copied |

## What is in our jar

`python tools/check_artifact.py <our jar> <Better Combat jar> <playerAnimator jar>`

| Question | Alpha 9, SHA-256 `15b9813a44401a2d…` |
|---|---|
| Classes outside `net.shadowmage.ancientwarfare` | none of 431 |
| Embedded jars | none |
| Files with the same content as one of the 369 of Better Combat or 132 of playerAnimator | none |
| Files in their namespaces | none |
| Names of their classes in our bytecode | in 4 class files, listed below. That is how Java refers to a class that is somewhere else |

The check finds files that were taken over, not code that was rewritten by hand. For that there is the origin of the code, above.

## Which of its classes we name

Public means the package `net.bettercombat.api`. Better Combat does not say which classes it promises to keep, so this goes by its package names.

| Class | Kind | Used for | Public replacement |
|---|---|---|---|
| `api.WeaponAttributes` and its parts | public | Attacks, pose, category, both hands | is public |
| `logic.PlayerAttackHelper.combineAttackRange` | internal | Reach of weapons that have none of their own | **Yes.** `attackRange()` if it is not 0, otherwise the reach of a hand plus `rangeBonus()`, both on `WeaponAttributes` |
| `logic.WeaponRegistry.getAttributes(ItemStack)` | internal | Finding the attributes of an item. Everything depends on it | None found in 2.4.0. The public component `WEAPON_PRESET_ID` only names a preset for some items. Worth asking the author for |
| `BetterCombatMod.getConfig`, `config.ServerConfig` | internal | Server settings: length of the wind-up, shortest time between blows | None found. Settings of our own would do, but could then differ from those for players |

playerAnimator is under the MIT license. `api.*` and `minecraftApi.PlayerAnimationRegistry` are made for others. `core.data.KeyframeAnimation`, `core.util.Vec3f` and `impl.animation.AnimationApplier` are not in its API packages, but its API only animates players, not NPCs.

The integration works and stays as it is. The one replacement that is possible today is X-02, to be done when that code is next changed.

## Two separate questions

1. **Is anything of Better Combat copied or passed on?** No, see above. "All Rights Reserved" reserves copying, changing and passing on. It does not by itself forbid another mod to work with a copy that the player has installed.
2. **May code under the GPL that names those classes be distributed as part of this mod?** Open. This is not about Better Combat's rights but about our own license: whether an optional part that refers to a mod with a license not compatible with the GPL makes one combined work with it, and whether that would need a permission from the holders of rights in Ancient Warfare 2. Views on this differ, and it does not follow from the first answer.

For the review before a release (W-111):

- The license that applies. The 2.4.0 jar says "All Rights Reserved" in `neoforge.mods.toml`, which NeoForge reads, and "GPL-3.0" in a `mods.toml` that is also in it. Ask the author which one holds, and whether he minds this integration.
- If it is the GPL, question 2 is settled as well.
- If not: whose permission an exception would need. KuroNeko87 can give one for the code from Bannerhost, but not for that of the other contributors of Ancient Warfare 2.
- Ways out if the review says no: a separate small add-on, or reading the weapon files without its classes.
