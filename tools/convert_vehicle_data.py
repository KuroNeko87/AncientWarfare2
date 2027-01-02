#!/usr/bin/env python3
"""Deterministic 1.12.2 -> 1.20.1 converter for siege engines and boats: their numbers, models, pictures, sounds, recipes and texts.

usage: convert_vehicle_data.py <1.12.2 checkout> <port checkout>
The numbers stood in Java classes there. This reads the assignments in their constructors, base class first, and stops at anything it does not know.
"""
import ast, json, math, pathlib, re, shutil, sys

root = pathlib.Path(sys.argv[1]) / "src/main"
code, old = root / "java/net/shadowmage/ancientwarfare", root / "resources/assets/ancientwarfare"
res = pathlib.Path(sys.argv[2]) / "src/main/resources"
NS = "ancientwarfarevehicle"
data, assets, core = res / f"data/{NS}", res / f"assets/{NS}", res / "assets/ancientwarfare"
def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
def copy(a, b): b.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(a, b)
def java(path): return re.sub(r"//[^\n]*", "", re.sub(r"/\*.*?\*/", "", (code / f"{path}.java").read_text("utf-8"), flags=re.S))
def number(text):
    """An expression of plain numbers, as Java would round it in the end."""
    tree = ast.parse(re.sub(r"(?<=[\d.])[fFdD]\b", "", text).strip(), mode="eval")
    if any(not isinstance(n, (ast.Expression, ast.BinOp, ast.UnaryOp, ast.Constant, ast.Add, ast.Sub, ast.Mult, ast.Div, ast.USub)) for n in ast.walk(tree)): raise SystemExit(f"not a number: {text}")
    v = round(eval(compile(tree, "", "eval")), 5)
    return int(v) if v == int(v) else v
lang = {}
for line in (old / "lang/en_US.lang").read_text("utf-8-sig").splitlines():
    if "=" in line: k, v = line.split("=", 1); lang[k.strip()] = v.strip()
text = {}

# ---- ammunition and upgrades by the names of their fields
MISSILES = {c: re.search(r'super\((.+?)\);', java(f"vehicle/missiles/{c}"))[1] for c in {m for m in re.findall(r"new (Ammo\w+)\(", java("vehicle/registry/AmmoRegistry"))}}
AMMO = {}
for field, cls, args in re.findall(r"(ammo\w+) = registerAmmoType\(new (Ammo\w+)\(([^)]*)\)", java("vehicle/registry/AmmoRegistry")):
    args = [a.strip() for a in args.split(",")]
    name = re.match(r'"(\w+)"', MISSILES[cls])[1] + (args[0] if "+ weight" in MISSILES[cls] else "") + ("_big" if args[-1] == "true" else "")
    AMMO[field] = f"{NS}:{name}"
if len(AMMO) != 51 or len(set(AMMO.values())) != 51: raise SystemExit(f"{len(AMMO)} kinds of ammunition")
def own_name(path): return re.search(r'super\("(\w+)"\)', java(path))[1]
UPGRADES = {f: f"{NS}:{own_name('vehicle/upgrades/' + c)}" for f, c in re.findall(r"(\w+Upgrade) = registerUpgrade\(new (\w+)\(\)", java("vehicle/registry/UpgradeRegistry"))}
ARMOR = {f: f"{NS}:{own_name('vehicle/armors/' + c)}" for f, c in re.findall(r"(armor\w+) = registerArmorType\(new (\w+)\(\)", java("vehicle/registry/ArmorRegistry"))}
if len(UPGRADES) != 7 or len(ARMOR) != 3: raise SystemExit(f"{UPGRADES} {ARMOR}")
RAM = re.search(r"batteringRamBaseDamage = (\d+);", java("core/config/AWCoreStatics"))[1]
TWEAK = dict(re.findall(r"public static (?:int|float) (vehicle(?:Upgrade|Armor)\w+) = ([\d.f]+);", java("core/config/AWCoreStatics")))
tweak = lambda n: number(TWEAK[f"vehicle{n}"])
# Accuracy counted from 0 to 1 and the upgrade added 3, which is perfect whatever it was before. Its text says 3 percent, so that is what it does here.
EFFECTS = {"speed": {"speed": tweak("UpgradeMaxSpeed")}, "aim": {"accuracy": tweak("UpgradeAccuracy")}, "reload": {"reload": -tweak("UpgradeReloadSpeed")}, "power": {"launch_speed": tweak("UpgradeProjectileSpeed")},
           "turret_pitch": {"pitch_range": tweak("UpgradePitchExtension")}, "pitch_up": {"pitch": tweak("UpgradePitchUp")}, "pitch_down": {"pitch": -tweak("UpgradePitchDown")}}
for n, e in EFFECTS.items(): write(data / f"aw_vehicle_upgrades/vehicle_upgrade_{n}.json", {"bay": "upgrade", **e})
weight = number(re.search(r"float weight = ([\d.]+f)", java("vehicle/armors/VehicleArmorBase"))[1])
for n in ("Iron", "Stone", "Obsidian"):
    write(data / f"aw_vehicle_upgrades/armor_{n.lower()}.json", {"bay": "armor", "protection": {k: tweak(f"Armor{n}{w}Defense") for k, w in (("general", "General"), ("fire", "Fire"), ("explosion", "Explosive"))}, "weight": weight})

# ---- what ammunition does
TAGS = {}
STATS = dict(re.findall(r"public int (ammo\w+) = (\d+);", java("vehicle/config/AWVehicleStatics")))
# What the methods onImpactWorld and onImpactEntity of each class do. The numbers that depend on the weight are functions of it.
DOES = {
    "AmmoArrow": {}, "AmmoBallShot": {}, "AmmoIronBallShot": {}, "AmmoHwachaRocket": {}, "AmmoGrapeShot": {}, "AmmoPebbleShot": {},
    "AmmoBallistaBolt": {"sounds": {"ground": f"{NS}:ballista_bolt_hit_ground", "creature": f"{NS}:ballista_bolt_hit_entity"}}, "AmmoBallistaBoltIron": {"sounds": {"creature": f"{NS}:ballista_bolt_hit_entity"}},
    "AmmoBallistaBoltExplosive": {"ignites": 3, "explosion": {"ground": 0.8, "creature": 1.2}}, "AmmoBallistaBoltFlame": {"ignites": 4, "fires": 1, "sounds": {"creature": f"{NS}:ballista_bolt_hit_entity"}},
    "AmmoHwachaRocketExplosive": {"ignites": 3, "explosion": {"ground": 0.6, "creature": 0.8}}, "AmmoHwachaRocketFlame": {"ignites": 2, "fires": 1}, "AmmoHwachaRocketAirburst": {"burst": {"into": f"{NS}:ammo_ball_shot", "count": 4, "speed": 10}},
    "AmmoCanisterShot": {"burst": lambda w: {"into": f"{NS}:ammo_iron_ball_shot", "count": w, "speed": 10, "steepness": 35}}, "AmmoClusterShot": {"burst": lambda w: {"into": f"{NS}:ammo_ball_shot", "count": w, "speed": 10, "steepness": 35}},
    "AmmoExplosiveShot": {"explosion": lambda w, big: dict.fromkeys(("ground", "creature"), round((7 if big else 3.5) * w / 45, 3))},
    "AmmoFlameShot": {"ignites": 3, "fires": lambda w: 1 if w < 15 else 5 if w < 30 else 13 if w < 45 else 21, "also_under_creatures": True}, "AmmoNapalmShot": {"ignites": 3, "lava": lambda w: 1 if w < 15 else 2 if w < 30 else 3 if w < 45 else 5, "also_under_creatures": True},
    "AmmoIronShot": {"breaks": lambda w: [round(5 + w * 0.2, 2), 5 + w]}, "AmmoStoneShot": {"breaks": lambda w: [round(5 + w * 0.2 * 0.6, 2), round(5 + w * 0.6, 2)]}}
NO_BLOW = {"AmmoCanisterShot", "AmmoClusterShot", "AmmoExplosiveShot", "AmmoHwachaRocketAirburst", "AmmoGrapeShot", "AmmoPebbleShot"}  # these have a damage that is never dealt
for field, cls, args in re.findall(r"(ammo\w+) = registerAmmoType\(new (Ammo\w+)\(([^)]*)\)", java("vehicle/registry/AmmoRegistry")):
    src, args = java(f"vehicle/missiles/{cls}"), [a.strip() for a in args.split(",") if a.strip()]
    w = int(args[0]) if args else None
    of = {k: v for k, v in re.findall(r"^\t\t(?:this\.)?(\w+) = ([^;]+);", src, re.M)}
    def value(k, otherwise=0):
        x = of.get(k, str(otherwise))
        if x == "damage": x = args[1]
        if "vehicleStats." in x: x = STATS[x.split(".")[-1]]
        return w if x == "weight" else number(x)
    weight, big = value("ammoWeight", 10), "true" in args
    o = {"weight": weight, **({"damage": value("entityDamage")} if cls not in NO_BLOW else {}), "shape": "rocket" if of.get("isRocket") == "true" else "bolt" if of.get("isArrow") == "true" else "ball",
         "texture": f"{NS}:textures/entity/ammo/" + re.search(r"vehicle/ammo/(\w+\.png)", src)[1], "size": round(2 * w / (w + 45), 3) if w else value("renderScale"), **({"burning": True} if of.get("isFlaming") == "true" else {}),
         **({"stays": True} if of.get("isPersistent") == "true" else {})}
    if "hasSecondaryAmmo" in src: o["scatters"] = {"into": AMMO[re.search(r"return AmmoRegistry\.(\w+);", src)[1]], "count": w}
    if of.get("isProximityAmmo") == "true": o["goes_off_near"] = {"ground": value("groundProximity"), "creature": value("entityProximity")}
    for k, v in DOES[cls].items(): o[k] = (v(w, big) if cls == "AmmoExplosiveShot" else v(w)) if callable(v) else v
    write(data / f"aw_ammunition/{AMMO[field].split(':')[1]}.json", o)

# ---- damage
for kind, tags in {"missile": ("is_projectile",), "burning_missile": ("is_projectile", "is_fire"), "explosive_missile": ("is_projectile", "is_explosion"), "battering_ram": ()}.items():
    write(data / f"damage_type/{kind}.json", {"message_id": f"{NS}.{kind}", "scaling": "when_caused_by_living_non_player", "exhaustion": 0.1, **({"effects": "burning"} if kind == "burning_missile" else {})})
    for t in tags: TAGS.setdefault(t, []).append(f"{NS}:{kind}")
for t, all in TAGS.items(): write(data.parent / f"minecraft/tags/damage_type/{t}.json", {"values": all})

# ---- materials
for name in ("Wood", "Iron"):
    src, levels = java(f"vehicle/entity/materials/VehicleMaterial{name}"), []
    for i in range(5):
        of = dict(re.findall(rf'level{i}\.(\w+) = "?([^";]+)"?;', src))
        # "misfireChance" was written down but never read
        levels.append({"health": number(of["hpFactor"]), "speed": number(of["speedForwardFactor"]), "turning": number(of["speedStrafeFactor"]), "weight": number(of["weightFactor"]), "accuracy": number(of["accuracyFactor"])})
    write(data / f"aw_vehicle_materials/{name.lower()}.json", {"levels": levels})
    for i, n in enumerate({"Wood": ("Rough Wood", "Treated Wood", "Ironshod Wood", "Iron Core Wood", "Iron Substitute"), "Iron": ("Rough Iron", "Fine Iron", "Tempered Iron", "Minor Alloy", "Major Alloy")}[name]):
        text[f"vehicle_material.{NS}.{name.lower()}.{i}"] = n

# ---- vehicles
HEALTH = dict(re.findall(r"public int (vehicle\w+Health) = (\d+);", java("vehicle/config/AWVehicleStatics")))
MECHANISM = {"Ballista": "ballista", "Catapult": "catapult", "Trebuchet": "trebuchet", "TrebuchetLarge": "trebuchet", "Cannon": "cannon", "Hwacha": "rockets", "BatteringRam": "ram"}
SOUND = {"BALLISTA": "ballista", "CATAPULT": "catapult", "TREBUCHET": "trebuchet"}
fields = re.findall(r"(\w+) = new (VehicleType\w+)\((\d+)\)", java("vehicle/registry/VehicleRegistry"))
if len(fields) != 21: raise SystemExit(f"{len(fields)} vehicles")
base = {m[0]: m[1] or "0" for m in re.findall(r"^\t(?:public |protected |)(?:float|boolean|int) (\w+)(?: = ([^;]+))?;", java("vehicle/entity/types/VehicleType"), re.M)}
looks = {}
for _, cls, num in fields:
    v, lists, sounds, texture, chain = dict(base), {"validAmmoTypes": [], "oversized": [], "validUpgrades": [], "validArmors": [], "displayTooltip": []}, {}, None, []
    c = cls
    while c != "VehicleType": chain.insert(0, c); c = re.search(rf"class {c} extends (\w+)", java(f"vehicle/entity/types/{c}"))[1]
    for c in chain:
        src = java(f"vehicle/entity/types/{c}"); body = src[src.index("super(typeNum);"):]
        body = body[:body.index("\n\t}")].replace("this.", "")
        lists["displayTooltip"] = []
        big = re.search(r"if \(AWVehicleStatics\.generalSettings\.oversizeAmmoEnabled\) \{(.*?)\n\t\t\}", body, re.S)
        for part, to in ((big[1] if big else "", "oversized"), (body.replace(big[0], "") if big else body, "validAmmoTypes")):
            lists[to] += [AMMO[a] for a in re.findall(r"validAmmoTypes\.add\(AmmoRegistry\.(\w+)\)", part)]
        for key, names in (("validUpgrades", UPGRADES), ("validArmors", ARMOR)):
            lists[key] += [names[a] for a in re.findall(key + r"\.add\(\w+Registry\.(\w+)\)", body)]
        lists["displayTooltip"] += [t.split(".")[-1] for t in re.findall(r'displayTooltip\.add\("([^"]+)"\)', body)]
        for r, a in re.findall(r"ammoBySoldierRank\.put\((\d), AmmoRegistry\.(\w+)\)", body): v[f"rank{r}"] = AMMO[a]
        for k, x in re.findall(r"^\t\t(\w+) = ([^;]+);", body, re.M): v[k] = x
        for what, s, volume in re.findall(r"void play(Firing|Reload)Sound\(VehicleBase vehicleBase\) \{\s*vehicleBase\.playSound\(AWVehicleSounds\.(\w+), (\d+), 1\)", src):
            sounds["fire" if what == "Firing" else "reload"] = {"sound": f"{NS}:{s.lower()}", "volume": int(volume)}
        t = re.search(r"textures/model/vehicle/(\w+)_1\.png", src); texture = t[1] if t else texture
    n, yes = lambda k: number(v[k]), lambda k: v[k] == "true"
    name = v["configName"].strip('"')
    mechanism = next((m for c, m in MECHANISM.items() if f"VehicleType{c}" in chain), None) or ({"BoatBallista": "ballista", "BoatCatapult": "catapult"}.get(cls.removeprefix("VehicleType")))
    offset = lambda p: {k: n(p + w) for k, w in (("forward", "ForwardsOffset"), ("side", "HorizontalOffset"), ("up", "VerticalOffset")) if n(p + w)}
    health = re.search(r"vehicleStats\.(\w+)", v["baseHealth"])[1]
    o = {"material": f"{NS}:" + ("iron" if "Iron" in v["vehicleMaterial"] else "wood"), "moves_on": "water" if "WATER" in v.get("movementType", "") else "land", "width": n("width"), "height": n("height"),
         "health": int(HEALTH[health]), "weight": n("weight"), "speed": number(f"({v['baseForwardSpeed']}) * 20"), "turning": number(f"({v['baseStrafeSpeed']}) * 20"),
         "rider": {**offset("rider"), **({"stands": True} if not yes("riderSits") else {}), **({"turns_with_turret": True} if yes("riderMovesWithTurret") else {})},
         "bays": {k: n(w) for k, w in (("ammunition", "ammoBaySize"), ("upgrade", "upgradeBaySize"), ("armor", "armorBaySize"), ("storage", "storageBaySize")) if n(w)}}
    if yes("combatEngine"):
        o["weapon"] = {"mechanism": mechanism, "pitch": [n("basePitchMin"), n("basePitchMax")], **({"aims": "pitch"} if yes("pitchAdjustable") else {"aims": "power"} if yes("powerAdjustable") else {}),
                       **({"turret": min(180, n("turretRotationMax"))} if yes("yawAdjustable") else {}), "launch_speed": n("baseMissileVelocityMax"), "accuracy": n("accuracy"), "most_weight": n("maxMissileWeight"), **({"damage": int(RAM)} if mechanism == "ram" else {}),
                       "pivot": offset("turret"), **({"muzzle": offset("missile")} if offset("missile") else {}), **sounds}
        if lists["validAmmoTypes"]: o["ammunition"] = lists["validAmmoTypes"]
        if lists["oversized"]: o["oversized_ammunition"] = lists["oversized"]
    o["upgrades"] = list(dict.fromkeys(lists["validUpgrades"] + lists["validArmors"]))
    o["engineers"] = {"may_use": yes("pilotableBySoldiers") and yes("combatEngine"), **({"nearest_target": n("minAttackDistance")} if yes("combatEngine") else {}), **({"ammunition": [v[f"rank{r}"] for r in range(3)]} if "rank0" in v else {})}
    o["traits"] = lists["displayTooltip"]
    write(data / f"aw_vehicles/{name}.json", o)
    looks[name] = (cls.removeprefix("VehicleType"), texture, int(num))
    text[f"vehicle.{NS}.{name}"] = lang[f"item.vehicleSpawner.{num}.name"]
for t in ("torsion", "gunpowder", "weight", "noturret", "midturret", "fullturret", "mobile", "fixed", "storage", "ram", "barrage", "large", "noweapon", "boat"): text[f"vehicle_trait.{NS}.{t}"] = lang[f"item.vehicleSpawner.tooltip.{t}"].replace("45'", "45°").replace("360'", "360°").replace("Countweight", "Counterweight")

# ---- models: every one is a tree of boxes
MODEL = {"BallistaStandTurret": "BallistaStand", "BallistaMobileTurret": "BallistaMobile", "TrebuchetLarge": "TrebuchetStandFixed"}
number_list = lambda t: [number(x) for x in t.split(",")]
def model(name, to):
    src, parts, size, roots = java(f"vehicle/model/Model{name}"), {}, None, []
    for var, call, args in re.findall(r"^\t\t(?:this\.)?(\w+)\.(\w+)\(([^;]*)\);", src, re.M):
        if call == "setHitchAngle": continue
        if call == "render":
            if var != "super": roots.append(var)
            continue
        p = parts.setdefault(var, {"children": {}, "boxes": []})
        if call == "setTextureOffset": p["uv"] = number_list(args)
        elif call == "setTextureSize": size = size or number_list(args); assert size == number_list(args)
        elif call == "setRotationPoint": p["pivot"] = number_list(args)
        elif call == "addBox": p["boxes"].append(number_list(args))
        elif call == "addChild": p["children"][args] = parts[args]; parts[args]["inside"] = True
        else: raise SystemExit(f"{name}: {call}")
    for var, args in re.findall(r"setPieceRotation\((\w+), ([^;]*)\);", src):
        r = number_list(args)
        if any(r): parts[var]["turned"] = [round(math.degrees(x), 3) for x in r]
    def tidy(p):
        out = {k: p[k] for k in ("uv", "pivot", "turned") if k in p and any(p[k])}
        if len(p["boxes"]) != 1 or len(p["boxes"][0]) != 6: raise SystemExit(f"{name}: {p['boxes']}")
        return {**out, "box": p["boxes"][0], **({"children": {k: tidy(c) for k, c in p["children"].items()}} if p["children"] else {})}
    lost = [v for v, p in parts.items() if "inside" not in p and v not in roots]
    if lost: raise SystemExit(f"{name}: nobody draws {lost}")
    write(assets / f"vehicle_models/{to}.json", {"texture": size, "parts": {r: tidy(parts[r]) for r in roots}})
for name, (cls, texture, num) in looks.items():
    model(MODEL.get(cls, cls), name)
for f in sorted((old / "textures/model/vehicle").rglob("*.png")): copy(f, assets / "textures/entity" / f.relative_to(old / "textures/model/vehicle"))
write(assets / "vehicle_looks.json", {name: {"model": f"{NS}:{name}", "textures": [f"{NS}:textures/entity/{texture}_{i}.png" for i in range(1, 6)], **({"scale": 2.5} if cls == "TrebuchetLarge" else {})} for name, (cls, texture, _) in looks.items()})
for m in ("Arrow2", "Shot"): model(m, {"Arrow2": "bolt", "Shot": "shot"}[m])

# ---- items
def icons(kind): return {k: v["textures"]["layer0"].split("/", 1)[1] for k, v in json.loads((old / f"blockstates/vehicle/{kind}.json").read_text("utf-8"))["variants"]["variant"].items()}
def icon(name, picture): copy(old / f"textures/items/{picture}.png", assets / f"textures/item/{picture.removeprefix('vehicle/')}.png"); write(assets / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{picture.removeprefix('vehicle/')}"}})
AMMO_ITEMS = {a.split(":")[1] for a in AMMO.values()}
for kind in ("ammo", "armor", "misc", "upgrade"):
    for name, picture in icons(kind).items():
        if kind == "ammo" and name not in AMMO_ITEMS: continue  # three arrows that were never registered
        icon(name, picture); text[f"item.{NS}.{name}"] = lang[f"item.{name}.name"]
        if kind == "ammo": text[f"item.{NS}.{name}.tooltip"] = lang[f"item.{name}.tooltip"]
missing = AMMO_ITEMS - set(icons("ammo"))
if missing: raise SystemExit(f"no picture of {missing}")
order = [n for n, _ in sorted(looks.items(), key=lambda e: e[1][2])]
pictures, overrides = icons("spawner"), []
for i, name in enumerate(order):
    for level in range(5):
        icon(f"vehicle/{name}_{level}", pictures[f"{name}_{level}"])
        overrides.append({"predicate": {f"{NS}:vehicle": i * 5 + level}, "model": f"{NS}:item/vehicle/{name}_{level}"})
write(assets / "models/item/spawner.json", {"parent": f"{NS}:item/vehicle/catapult_stand_0", "overrides": overrides})

# ---- sounds
sounds = json.loads((root / f"resources/assets/{NS}/sounds.json").read_text("utf-8"))
for s in sounds.values(): s.pop("category", None)
write(assets / "sounds.json", sounds)
for f in sorted((root / f"resources/assets/{NS}/sounds").glob("*.ogg")): copy(f, assets / "sounds" / f.name)

# ---- recipes
ORE = {"string": "forge:string", "chest": "forge:chests/wooden", "cobblestone": "forge:cobblestone", "dustRedstone": "forge:dusts/redstone", "feather": "forge:feathers", "gunpowder": "forge:gunpowder", "ingotGold": "forge:ingots/gold",
       "ingotIron": "forge:ingots/iron", "leather": "forge:leather", "obsidian": "forge:obsidian", "plankWood": "minecraft:planks", "stickWood": "forge:rods/wooden", "stone": "forge:stone"}
def needed(o):
    count = {"count": o["count"]} if o.get("count", 1) != 1 else {}
    if "ore" in o:
        if o["ore"] == "blockCactus": return {"item": "minecraft:cactus", **count}
        if o["ore"] == "paper": return {"item": "minecraft:paper", **count}
        return {"tag": ORE[o["ore"]], **count}
    n, meta = o["item"], o.get("data")
    if n.startswith(NS + ":") and meta is None: return {"item": n, **count}
    if (n, meta) == ("minecraft:wool", 32767): return {"tag": "minecraft:wool", **count}
    if (n, meta) in (("minecraft:coal", 0), ("minecraft:flint", None), ("minecraft:piston", None)): return {"item": n, **count}
    if (n, meta) == ("minecraft:clay", None): return {"item": "minecraft:clay", **count}
    raise SystemExit(f"unmapped {o}")
number_of = {num: n for n, (_, _, num) in looks.items()}
count = 0
for f in sorted((old / "research_recipes/vehicle").rglob("*.json")):
    o = json.loads(f.read_text("utf-8")); r = o["result"]
    out = {"item": r["item"], "count": r.get("count", 1)}
    if r["item"] == f"{NS}:spawner": out = {"item": r["item"], "count": 1, "nbt": f'{{vehicle:{{kind:"{NS}:{number_of[r["data"]]}",level:{re.fullmatch(r"{spawnData:{level:([0-4])}}", r["nbt"])[1]}}}}}'}
    items = [needed(i) for i in o["ingredients"]]
    write(res / f"data/ancientwarfare/recipes/vehicle/{f.relative_to(old / 'research_recipes/vehicle').with_suffix('').as_posix()}.json",
          {"type": "ancientwarfare:research_counted", "research": f"ancientwarfare:{o['research']}", "ingredients": items, "result": out}); count += 1
if count != 186: raise SystemExit(f"{count} recipes")
for shot, nuggets, xp in re.findall(r"AmmoRegistry\.(ammoIronShot\d+)\)\), new ItemStack\(Items\.IRON_NUGGET, (\d+)\), ([\d.]+)f", java("vehicle/registry/SmeltingRecipeRegistry")):
    name = AMMO[shot].split(":")[1]
    write(res / f"data/ancientwarfare/recipes/vehicle/smelting/{name}.json", {"type": "minecraft:smelting", "category": "misc", "ingredient": {"item": AMMO[shot]}, "result": {"item": "minecraft:iron_nugget", "count": int(nuggets)}, "experience": float(xp), "cookingtime": 200})

# ---- text
KEYS = {"forward": "forward", "reverse": "reverse", "left": "left", "right": "right", "fire": "fire", "aim_up": "ascend.aim.up", "aim_down": "descend.aim.down", "ammo_previous": "ammo.prev", "ammo_next": "ammo.next", "turret_left": "turret.left",
        "turret_right": "turret.right", "mouse_aim": "mouse.aim", "ammo_select": "ammo.select"}
for k, o in KEYS.items(): text[f"key.{NS}.{k}"] = lang[f"keybind.vehicle.{o}"]
text[f"key.categories.{NS}"] = lang["keybind.category.awVehicles"]
text[f"message.{NS}.no_ammunition"] = lang["gui.ancientwarfarevehicles.ammo.no_ammo"]
text |= json.loads((pathlib.Path(__file__).parent / "lang_vehicle_en_us.json").read_text("utf-8"))
write(assets / "lang/en_us.json", dict(sorted(text.items())))
print(f"{len(looks)} vehicles, {len(AMMO)} kinds of ammunition, {count} recipes")
