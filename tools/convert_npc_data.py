#!/usr/bin/env python3
"""Deterministic 1.12.2 -> 1.20.1 converter for factions, their people, weapons, voices and skins.

usage: convert_npc_data.py <1.12.2 checkout> <port checkout>
Skins and voices go into media/npc_media.zip, which the build unpacks; thousands of small files would only be in the way in the source folder.
"""
import json, pathlib, re, shutil, sys, zipfile

old = pathlib.Path(sys.argv[1]) / "src/main/resources/assets"
port = pathlib.Path(sys.argv[2])
src, res = old / "ancientwarfare", port / "src/main/resources"
NS = "ancientwarfarenpc"
def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")

# ---- factions and what their people are like
ATTRIBUTES = {"generic.maxHealth": "health", "generic.movementSpeed": "speed", "generic.followRange": "follow_range", "generic.attackDamage": "damage", "generic.armor": "armor",
              "generic.armorToughness": "armor_toughness", "generic.knockbackResistance": "knockback_resistance"}
MOUNTS = {"EntityHorse": "horse", "EntitySkeletonHorse": "skeleton_horse", "EntityZombieHorse": "zombie_horse", "EntityChicken": "chicken", "EntitySpider": "spider", "EntityLlama": "llama", "EntityPig": "pig",
          "EntityPolarBear": "polar_bear"}
RENAMED = {"minecraft:skull": "minecraft:skeleton_skull"}
def person(j):
    out = {}
    for k, v in j.items():
        if k == "attributes":
            for a, x in v.items(): out[ATTRIBUTES[a]] = x
        elif k == "additional_attributes":
            for a, x in v.items():
                if a == "horse_entity": out["mount"] = "minecraft:" + MOUNTS[x.split(".")[-1]]
                elif a == "entity_sound": out["voice"] = x
                elif a in ("undead", "burns_in_sun", "heal_per_try", "can_swim"): out[a] = x
                else: raise SystemExit(f"unknown attribute {a}")
        elif k == "equipment": out[k] = {s: RENAMED.get(i, i) for s, i in v.items() if s in ("mainhand", "offhand", "head", "chest", "legs", "feet")}
        elif k == "experience_drop": out["experience"] = v
        elif k == "height": out[k] = [v["min"], v["max"]]
        elif k == "spells": out[k] = [s for s in v.split(",") if s]
        elif k in ("enabled", "can_swim", "can_break_doors", "loot_table", "thinness"): out[k] = v
        elif k in ("npc_subtypes",): pass
        else: raise SystemExit(f"unknown key {k}")
    return out
d = json.loads((src / "registry/npc/faction_npc_defaults.json").read_text("utf-8")); g = json.loads((src / "registry/npc/factions.json").read_text("utf-8"))
def people(j): return {"all": person(j), "types": {t: person(x) for t, x in j.get("npc_subtypes", {}).items()}}
FIX = {"lizardmen": "lizardman"}  # misspelt in two lists of 1.12.2, so nobody ever fought the lizardmen on purpose
hostile = {FIX.get(k, k): v for k, v in g["defaults"]["hostile_towards_factions"].items()}
s = g["defaults"]["standing_settings"]
write(res / f"data/{NS}/aw_factions/_defaults.json", {"standing": {"start": s["player_default_standing"], "can_change": s["standing_can_change"], **s["standing_changes"]}, "targets": f"#{NS}:targets/hostile", **people(d["defaults"])})
for f in g["factions"]:
    name = f["name"]; s = f.get("standing_settings", {}); standing = {}
    if "player_default_standing" in s: standing["start"] = s["player_default_standing"]
    if "standing_can_change" in s: standing["can_change"] = s["standing_can_change"]
    standing.update(s.get("standing_changes", {}))
    enemies = {**hostile, **{FIX.get(k, k): v for k, v in f.get("hostile_towards_factions", {}).items()}}
    out = {"color": "#" + f["color"], **({"standing": standing} if standing else {}), "enemies": sorted(k for k, v in enemies.items() if v and k != name)}
    if f.get("targets", {}).get("lists") == ["friendly"]: out["targets"] = f"#{NS}:targets/friendly"
    p = people(d["factions"].get(name, {})); out.update({k: v for k, v in p.items() if v})
    write(res / f"data/{NS}/aw_factions/{name}.json", out)
hostiles = ("blaze cave_spider elder_guardian ender_dragon endermite evoker ghast giant guardian husk illusioner magma_cube shulker silverfish skeleton skeleton_horse slime spider stray vex vindicator witch wither "
            "wither_skeleton zombie zombie_horse zombified_piglin zombie_villager").split()
newer = "drowned phantom pillager ravager hoglin zoglin piglin piglin_brute warden".split()  # joined the game later, and belong with the others
def tag(path, values): write(res / f"data/{NS}/tags/entity_types/{path}.json", {"values": values})
tag("targets/hostile", [f"minecraft:{x}" for x in hostiles + newer]); tag("targets/friendly", [f"minecraft:{x}" for x in ("snow_golem", "villager", "iron_golem", "wandering_trader")])

# ---- weapons, shields, tools
out = res / f"assets/{NS}"
for d2 in ("models/item", "textures/item"): shutil.rmtree(out / d2, ignore_errors=True)
def ref(v): return v if v.startswith("#") else f"{NS}:item/" + v.split("npc/")[-1] if "npc/" in v else "minecraft:" + v.replace("items/", "item/").replace("blocks/planks_oak", "block/oak_planks").split(":")[-1]
def convert(name):
    j = json.loads((src / f"models/item/npc/{name}.json").read_text("utf-8"))
    j.pop("credit", None); j.pop("__comment", None)
    if "parent" in j: j["parent"] = ref(j["parent"]) if "npc/" in j["parent"] else "minecraft:" + j["parent"].split(":")[-1]
    if "textures" in j: j["textures"] = {k: ref(v) for k, v in j["textures"].items()}
    if "elements" in j and j.get("textures"): j["textures"].setdefault("particle", "#" + next(iter(j["textures"])))  # what flies off when it breaks
    for e in j.get("elements", []):
        e.pop("name", None); e["faces"] = {k: v for k, v in e["faces"].items() if v["texture"] != "#missing"}  # never painted
    for o in j.get("overrides", []): o["model"] = ref(o["model"])
    write(out / f"models/item/{name}.json", j)
SKIP = re.compile(r"baton|order|food_bundle|coin")
for f in sorted((src / "models/item/npc").glob("*.json")):
    if not SKIP.search(f.stem): convert(f.stem)
for f in sorted((src / "textures/items/npc").glob("*.png")):
    if not SKIP.search(f.stem) and not re.search("instrument|spawner", f.stem):
        (out / "textures/item").mkdir(parents=True, exist_ok=True); shutil.copyfile(f, out / "textures/item" / f.name)
shutil.copyfile(src / "textures/items/npc/coin.png", out / "textures/item/coin.png")
shutil.copyfile(src / "textures/items/npc/food_bundle.png", out / "textures/item/food_bundle.png")
write(out / "models/item/food_bundle.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/food_bundle"}})
write(out / "models/item/coin.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/coin"}})
for role in "soldier soldier_elite archer archer_elite cavalry mounted_archer leader leader_elite priest spellcaster siege_engineer bard trader civilian_female civilian_male".split():
    write(out / f"models/item/faction_{role}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
for f in (out / "models/item").glob("*.json"):  # nothing may point at a missing file
    j = json.loads(f.read_text("utf-8"))
    for r in [j.get("parent", "")] + [o["model"] for o in j.get("overrides", [])]:
        if r.startswith(NS) and not (out / f"models/{r.split(':')[1]}.json").exists(): raise SystemExit(f"{f.name}: no model {r}")
    for t in j.get("textures", {}).values():
        if t.startswith(NS) and not (out / f"textures/{t.split(':')[1]}.png").exists(): raise SystemExit(f"{f.name}: no texture {t}")

# ---- voices
voices = {x["voice"] for f in (res / f"data/{NS}/aw_factions").glob("*.json") for x in [json.loads(f.read_text("utf-8"))] for x in [x.get("all", {}), *x.get("types", {}).values()] if "voice" in x}
sounds = json.loads((old / f"{NS}/sounds.json").read_text("utf-8")); kept, files = {}, {}
for v in sorted(voices):
    for what in ("attack", "hurt", "death"):
        key = f"{v}_{what}"
        if key not in sounds: print("no sound", key); continue
        names = [e if isinstance(e, str) else e["name"] for e in sounds[key]["sounds"]]; ok = []
        for n in names:
            f = old / n.split(":")[0] / "sounds" / f"{n.split(':')[1]}.ogg"
            if f.exists(): files[f"assets/{NS}/sounds/voice/{f.name.lower()}"] = f; ok.append(f"{NS}:voice/{f.stem.lower()}")
        if ok: kept[key] = {"sounds": sorted(set(ok))}
write(out / "sounds.json", kept)

# ---- skins
skins = {}
def clean(n): return re.sub(r"[^a-z0-9_./-]", "_", n.lower())
known = {f.name: f for f in (src / "skin_pack").glob("*.png")}
for line in (src / "skin_pack/skin_pack.meta").read_text("utf-8", "replace").splitlines():
    if "=" in line:
        kind, png = line.strip().split("=", 1)
        if png in known: skins.setdefault(kind, []).append(clean(png[:-4]))
for n, f in known.items(): files[f"assets/{NS}/textures/entity/npc/{clean(n)}"] = f
files[f"assets/{NS}/textures/entity/npc/npc_default.png"] = src / "textures/entity/npc/npc_default.png"
write(out / "npc_skins.json", {k: sorted(set(v)) for k, v in sorted(skins.items())})
(port / "media").mkdir(exist_ok=True)
with zipfile.ZipFile(port / "media/npc_media.zip", "w", zipfile.ZIP_STORED) as z:
    for name in sorted(files): z.writestr(zipfile.ZipInfo(name, (2020, 1, 1, 0, 0, 0)), files[name].read_bytes())

# ---- spells of the old wizards
SPELLS = """arc=electrocute;arcane_jammer=counterspell;banish=slow;black_hole=black_hole;blink=teleport;blizzard=blizzard;chain_lightning=chain_lightning;cobwebs=root;curse_of_enfeeblement=blight;curse_of_undeath=raise_dead;
darkness_orb=wither_skull;dart=poison_arrow;decay=blight;decoy=invisibility;diamondflesh=fortify;disintegration=eldritch_blast;entrapment=arcane_shackle;fire_sigil=wall_of_fire;fireball=fireball;firebolt=firebolt;fireskin=heat_surge;
flame_ray=fire_breath;font_of_vitality=cloud_of_regeneration;freeze=cone_of_cold;frost_ray=ray_of_frost;frost_sigil=frostwave;greater_fireball=magma_bomb;greater_ward=fortify;hailstorm=blizzard;ice_charge=icicle;ice_lance=ice_block;
ice_shroud=frostwave;ice_statue=ice_block;iceball=icicle;ignite=firebolt;intimidate=slow;invisibility=invisibility;ironflesh=oakskin;life_drain=ray_of_siphoning;lightning_arrow=lightning_lance;lightning_bolt=lightning_bolt;
lightning_disc=ball_lightning;lightning_hammer=thunderstorm;lightning_ray=electrocute;lightning_web=chain_lightning;magic_missile=magic_missile;mind_trick=slow;oakflesh=oakskin;paralysis=slow;poison=poison_splash;poison_bomb=acid_orb;
reversal=cleanse;ring_of_fire=heat_surge;slime=acid_orb;smoke_bomb=evasion;snare=root;spider_swarm=firefly_swarm;static_aura=charge;summon_blaze=blaze_storm;summon_ice_giant=summon_polar_bear;summon_ice_wraith=icicle;
summon_lightning_wraith=ball_lightning;summon_phoenix=flaming_barrage;summon_shadow_wraith=summon_vex;summon_skeleton=raise_dead;summon_skeleton_legion=raise_dead;summon_storm_elemental=ball_lightning;summon_wither_skeleton=raise_dead;
summon_zombie=raise_dead;thunderbolt=lightning_bolt;thunderstorm=thunderstorm;tornado=gust;ward=fortify;whirlwind=gust;wither=wither_skull;wither_skull=wither_skull;*=magic_missile"""
rules = [{"original": f"ebwizardry:{a}", "type": "spell", "replacements": [{"id": f"irons_spellbooks:{b}"}], "fallback": "none"} for a, b in (x.strip().split("=") for x in SPELLS.split(";"))]
write(res / "data/ancientwarfare/aw_replacements/legacy/spell.json", {"priority": -100, "rules": rules})
print(f"{len(g['factions'])} factions, {len(list((out / 'models/item').glob('*.json')))} item models, {len(kept)} voices, {len(skins)} kinds of skin, {len(files)} media files, {len(rules)} spell rules")
