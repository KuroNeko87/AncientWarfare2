#!/usr/bin/env python3
"""Turns a datapack made for Ancient Warfare 2 on 1.20.1 into one for 1.21.1.

usage: convert_datapack_1_21.py <datapack folder> <new folder>

The old folder is only read. Everything that is not carried over one to one is listed at the end and in conversion-report.txt.
Structure files need no change: the game upgrades them when it reads them. They only move to another folder.
"""
import json, pathlib, re, shutil, sys

DATA_FORMAT = 48
FOLDERS = {"loot_tables": "loot_table", "recipes": "recipe", "structures": "structure", "advancements": "advancement", "predicates": "predicate", "item_modifiers": "item_modifier",
           "functions": "function", "tags/blocks": "tags/block", "tags/items": "tags/item", "tags/entity_types": "tags/entity_type", "tags/fluids": "tags/fluid", "tags/functions": "tags/function"}
# Forge's shared tags that got another name; the others only moved from "forge" to "c".
TAGS = {"string": "strings", "stone": "stones", "sand": "sands", "netherrack": "netherracks", "leather": "leathers", "gunpowder": "gunpowders", "cobblestone": "cobblestones", "slimeballs": "slime_balls",
        "gravel": "gravels", "glass": "glass_blocks", "glass_panes": "glass_panes", "end_stones": "end_stones", "obsidian": "obsidians", "seeds": "seeds", "heads": "heads", "bookshelves": "bookshelves"}
NAMES = {"minecraft:grass": "minecraft:short_grass", "minecraft:scute": "minecraft:turtle_scute"}
OPERATIONS = {"addition": "add_value", "multiply_base": "add_multiplied_base", "multiply_total": "add_multiplied_total"}
COLORS = "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split()
# Numbers from 1.12.2 that were never translated; Minecraft has ignored them since 1.13.
ENCHANTMENTS = {0: "protection", 1: "fire_protection", 2: "feather_falling", 3: "blast_protection", 4: "projectile_protection", 5: "respiration", 6: "aqua_affinity", 7: "thorns", 8: "depth_strider",
                9: "frost_walker", 10: "binding_curse", 16: "sharpness", 17: "smite", 18: "bane_of_arthropods", 19: "knockback", 20: "fire_aspect", 21: "looting", 22: "sweeping_edge", 32: "efficiency",
                33: "silk_touch", 34: "unbreaking", 35: "fortune", 48: "power", 49: "punch", 50: "flame", 51: "infinity", 61: "luck_of_the_sea", 62: "lure", 70: "mending", 71: "vanishing_curse"}
EFFECTS = [None, "speed", "slowness", "haste", "mining_fatigue", "strength", "instant_health", "instant_damage", "jump_boost", "nausea", "regeneration", "resistance", "fire_resistance", "water_breathing",
           "invisibility", "blindness", "night_vision", "hunger", "weakness", "poison", "wither", "health_boost", "absorption", "saturation", "glowing", "levitation", "luck", "unluck", "slow_falling",
           "conduit_power", "dolphins_grace", "bad_omen", "hero_of_the_village", "darkness"]
PATTERNS = {"bs": "stripe_bottom", "ts": "stripe_top", "ls": "stripe_left", "rs": "stripe_right", "cs": "stripe_center", "ms": "stripe_middle", "drs": "stripe_downright", "dls": "stripe_downleft",
            "ss": "small_stripes", "cr": "cross", "sc": "straight_cross", "bl": "square_bottom_left", "br": "square_bottom_right", "tl": "square_top_left", "tr": "square_top_right", "bo": "border",
            "cbo": "curly_border", "bri": "bricks", "gra": "gradient", "gru": "gradient_up", "cre": "creeper", "sku": "skull", "flo": "flower", "moj": "mojang", "glb": "globe", "pig": "piglin", "mc": "circle",
            "mr": "rhombus", "hh": "half_horizontal", "vh": "half_vertical", "hhb": "half_horizontal_bottom", "vhr": "half_vertical_right", "bt": "triangle_bottom", "tt": "triangle_top",
            "bts": "triangles_bottom", "tts": "triangles_top", "ld": "diagonal_left", "rd": "diagonal_right", "lud": "diagonal_up_left", "rud": "diagonal_up_right"}


class Number(float):
    """Remembers how it was written, so that what stays in custom data keeps its type."""
    def __new__(cls, text):
        self = float.__new__(cls, re.sub(r"[bBsSlLfFdD]$", "", text)); self.text = text; return self

    def plain(self):
        return int(self) if self == int(self) else float(self)


class Snbt:
    def __init__(self, text): self.s, self.i = text, 0

    def skip(self):
        while self.i < len(self.s) and self.s[self.i].isspace(): self.i += 1

    def expect(self, c):
        self.skip()
        if self.s[self.i] != c: raise ValueError(f"expected {c} at {self.i} in {self.s}")
        self.i += 1

    def peek(self): self.skip(); return self.s[self.i]

    def word(self):
        c = self.peek()
        if c in "\"'":
            self.i += 1; out = ""
            while self.s[self.i] != c:
                if self.s[self.i] == "\\": self.i += 1
                out += self.s[self.i]; self.i += 1
            self.i += 1; return out, True
        m = re.compile(r"[A-Za-z0-9._+\-]+").match(self.s, self.i); self.i = m.end(); return m[0], False

    def value(self):
        c = self.peek()
        if c == "{":
            self.i += 1; out = {}
            while self.peek() != "}":
                key = self.word()[0]; self.expect(":"); out[key] = self.value()
                if self.peek() == ",": self.i += 1
            self.i += 1; return out
        if c == "[":
            self.i += 1; out = []; kind = re.compile(r"\s*([BIL]);").match(self.s, self.i)
            if kind: self.i = kind.end()
            while self.peek() != "]":
                out.append(self.value())
                if self.peek() == ",": self.i += 1
            self.i += 1; return out
        text, quoted = self.word()
        if quoted: return text
        if text in ("true", "false"): return text == "true"
        return Number(text) if re.fullmatch(r"-?(\d+\.?\d*|\.\d+)([eE][-+]?\d+)?[bBsSlLfFdD]?", text) else text


def snbt(v):
    if isinstance(v, bool): return "true" if v else "false"
    if isinstance(v, Number): return v.text
    if isinstance(v, (int, float)): return str(v)
    if isinstance(v, str): return json.dumps(v, ensure_ascii=False)
    if isinstance(v, list): return "[" + ",".join(map(snbt, v)) + "]"
    return "{" + ",".join(f"{k if re.fullmatch(r'[A-Za-z0-9._+-]+', k) else json.dumps(k)}:{snbt(x)}" for k, x in v.items()) + "}"


def num(v): return v.plain() if isinstance(v, Number) else v


def spaced(i): return i if ":" in i else f"minecraft:{i}"


def enchantment(i):
    if isinstance(i, Number): return "minecraft:" + ENCHANTMENTS[i.plain()]
    return "minecraft:sweeping_edge" if spaced(i) == "minecraft:sweeping" else spaced(i)


def convert_nbt(item, nbt, notes):
    """Item settings as 1.21 has them. What belongs to a mod nobody here knows stays in custom_data, as Minecraft does it itself."""
    if isinstance(nbt, str): nbt = Snbt(nbt).value()
    nbt, out = dict(nbt), {}
    damage = num(nbt.pop("Damage", 0))
    if damage: out["minecraft:damage"] = damage
    cost = num(nbt.pop("RepairCost", 0))
    if cost: out["minecraft:repair_cost"] = cost
    if nbt.pop("Unbreakable", False): out["minecraft:unbreakable"] = {}
    for old, new in (("Enchantments", "minecraft:enchantments"), ("StoredEnchantments", "minecraft:stored_enchantments")):
        if old in nbt:
            out[new] = {"levels": {enchantment(e["id"]): num(e["lvl"]) for e in nbt.pop(old)}}
    display = nbt.pop("display", {})
    if "Name" in display: out["minecraft:custom_name"] = json.dumps(json.loads(display["Name"]), ensure_ascii=False)
    if "Lore" in display: out["minecraft:lore"] = display["Lore"]
    if "color" in display: out["minecraft:dyed_color"] = num(display["color"])
    potion = {}
    if "Potion" in nbt: potion["potion"] = spaced(nbt.pop("Potion"))
    if "CustomPotionColor" in nbt: potion["custom_color"] = num(nbt.pop("CustomPotionColor"))
    if "CustomPotionEffects" in nbt:
        potion["custom_effects"] = []
        for e in nbt.pop("CustomPotionEffects"):
            effect = {"id": "minecraft:" + EFFECTS[num(e["Id"])], "duration": num(e.get("Duration", 0)), "amplifier": num(e.get("Amplifier", 0))}
            if num(e.get("Ambient", 0)): effect["ambient"] = True
            if not num(e.get("ShowParticles", 1)): effect["show_particles"] = False
            potion["custom_effects"].append(effect)
    if potion: out["minecraft:potion_contents"] = potion
    hidden = num(nbt.pop("HideFlags", 0))
    if hidden & 32: out["minecraft:hide_additional_tooltip"] = {}
    if hidden & ~32: notes.append(f"{item}: HideFlags {hidden & ~32} left out; each component has its own show_in_tooltip now")
    if "BlockStateTag" in nbt: out["minecraft:block_state"] = {k: snbt(v) if not isinstance(v, str) else v for k, v in nbt.pop("BlockStateTag").items()}
    if "EntityTag" in nbt:
        entity = nbt.pop("EntityTag")
        if entity == {"id": spaced(item).removesuffix("_spawn_egg")}: pass  # the egg says so by itself
        else: out["minecraft:entity_data"] = snbt(entity)
    if "BlockEntityTag" in nbt:
        entity = nbt.pop("BlockEntityTag")
        patterns = entity.pop("Patterns", None)
        if patterns: out["minecraft:banner_patterns"] = [{"pattern": "minecraft:" + PATTERNS[p["Pattern"]], "color": COLORS[num(p["Color"])]} for p in patterns]
        if not (patterns and set(entity) <= {"id"}):
            if "id" not in entity: notes.append(f"{item}: BlockEntityTag without an id"); entity["id"] = item
            out["minecraft:block_entity_data"] = snbt(entity)
    if item == "ancientwarfarenpc:coin" and "metal" in nbt: out["ancientwarfarenpc:metal"] = nbt.pop("metal")
    if item == "ancientwarfare:research_note" and "researchName" in nbt: out["ancientwarfare:research"] = "ancientwarfare:" + nbt.pop("researchName").removeprefix("research.")
    if item == "ancientwarfarenpc:npc_spawner":
        if "npcType" in nbt: out["ancientwarfarenpc:npc_kind"] = nbt.pop("npcType")
        if "npcStoredData" in nbt: notes.append(f"{item}: a packed-up person cannot be converted here; pack one up in 1.21.1"); nbt.pop("npcStoredData")
    if item == "ancientwarfareautomation:worksite_upgrade" and "upgrade" in nbt: out["ancientwarfareautomation:site_upgrade"] = nbt.pop("upgrade")
    if item == "ancientwarfarevehicle:spawner" and "vehicle" in nbt: out["ancientwarfarevehicle:vehicle"] = {k: num(v) for k, v in nbt.pop("vehicle").items()}
    if item in ("ancientwarfarestructure:structure_builder", "ancientwarfarestructure:construction_plan") and "building" in nbt: out["ancientwarfarestructure:building"] = nbt.pop("building")
    if nbt:
        out["minecraft:custom_data"] = snbt(nbt)
        notes.append(f"{item}: {', '.join(nbt)} kept as custom data; if the item is of another mod, look up how that mod stores it on 1.21.1")
    return out


def tag(name):
    ns, path = name.split(":", 1) if ":" in name else ("minecraft", name)
    if ns != "forge": return NAMES.get(name, name)
    head, _, rest = path.partition("/")
    return "c:" + TAGS.get(head, head) + ("/" + rest if rest else "")


def settings(o, notes, key="item"):
    """An item with "nbt" becomes one with "components"."""
    if "nbt" in o:
        found = convert_nbt(o[key], o.pop("nbt"), notes)
        if found: o["components"] = found


def ingredient(o, notes):
    if o.get("type") in ("forge:partial_nbt", "forge:nbt"):
        return {"type": "neoforge:components", "items": o.get("item", o.get("items")), "components": convert_nbt(o.get("item", ""), o["nbt"], notes), "strict": o["type"] == "forge:nbt"}
    return o


def loot_function(o, item, notes, where):
    f = o["function"].removeprefix("minecraft:")
    if f == "set_nbt":
        found = convert_nbt(item, o.pop("tag"), notes)
        o["function"] = "minecraft:set_components"; o["components"] = found
    elif f == "looting_enchant": o["function"] = "minecraft:enchanted_count_increase"; o["enchantment"] = "minecraft:looting"
    elif f == "enchant_with_levels": o["options"] = "#minecraft:on_random_loot" if o.pop("treasure", False) else "#minecraft:non_treasure"
    elif f == "enchant_randomly":
        if "enchantments" in o: o["options"] = o.pop("enchantments"); o["only_compatible"] = False
        else: o["options"] = "#minecraft:on_random_loot"
    elif f == "set_attributes":
        for i, m in enumerate(o["modifiers"]):
            m["operation"] = OPERATIONS.get(m["operation"], m["operation"]); m.pop("name", None)
            m["id"] = "ancientwarfare:loot/" + re.sub(r"[^a-z0-9_/]", "_", where) + (f"_{i}" if i else "")
    elif f == "copy_nbt":
        if all(op["target"].startswith("BlockEntityTag.") for op in o.get("ops", [])) and o.get("source") == "block_entity":
            o["function"] = "minecraft:copy_components"; o.pop("ops"); o["include"] = ["minecraft:block_entity_data"]
            notes.append(f"{where}: copy_nbt into BlockEntityTag became copy_components of block_entity_data, which only blocks of this mod offer")
        else: notes.append(f"{where}: copy_nbt has no simple counterpart and was left as it is; see copy_custom_data")


COUNTS = ("set_count", "limit_count", "enchanted_count_increase", "looting_enchant")


def counts_last(functions):
    """1.21 refuses settings for a pile that is larger than the item allows, such as two potions, so the settings come first."""
    if not any(f.get("function", "").endswith("set_components") for f in functions): return functions
    return sorted(functions, key=lambda f: f["function"].removeprefix("minecraft:") in COUNTS)


def walk(o, notes, where, item="", kind=""):
    if isinstance(o, list): return [walk(v, notes, where, item, kind) for v in o]
    if isinstance(o, str): return "#" + tag(o[1:]) if o.startswith("#") else NAMES.get(o, o)
    if not isinstance(o, dict): return o
    o = dict(o)
    if kind == "loot_table":
        if o.get("type") == "minecraft:loot_table" and "name" in o: o["value"] = o.pop("name")
        if o.get("type") in ("minecraft:item", "ancientwarfare:item"): item = o.get("name", "")
        if "function" in o: loot_function(o, item, notes, where)
    if kind == "recipe": o = ingredient(o, notes)
    if kind == "recipe" and isinstance(o.get("result"), dict) and "item" in o["result"]:
        r = o["result"]; settings(r, notes); o["result"] = {"id": r.pop("item"), **r}
    if kind == "recipe" and isinstance(o.get("result"), str): o["result"] = {"id": o["result"]}
    if kind in ("aw_trades", "aw_encounters") and "item" in o: settings(o, notes)
    if kind != "loot_table" and isinstance(o.get("conditions"), list):
        o = {("neoforge:conditions" if k == "conditions" else k): v for k, v in o.items()}
        for c in o["neoforge:conditions"]:
            if isinstance(c.get("type"), str): c["type"] = c["type"].replace("forge:", "neoforge:", 1) if c["type"].startswith("forge:") else c["type"]
    if isinstance(o.get("tag"), str) and kind != "loot_table": o["tag"] = tag(o["tag"])
    if o.get("loader", "").startswith("forge:"): o["loader"] = "neo" + o["loader"]
    skip = ("components", "neoforge:conditions")
    done = {k: v if k in skip else walk(v, notes, where, item, kind) for k, v in o.items()}
    if kind == "loot_table" and isinstance(done.get("functions"), list): done["functions"] = counts_last(done["functions"])
    return done


def place(rel):
    """Where a file of the old pack goes."""
    parts = rel.parts
    if parts[0] != "data" or len(parts) < 3: return rel, ""
    ns, rest = parts[1], "/".join(parts[2:])
    kind = parts[2]
    for old, new in FOLDERS.items():
        if rest.startswith(old + "/"): rest = new + rest[len(old):]; kind = new; break
    if ns == "forge":
        ns = "c"
        if kind.startswith("tags/"):
            head = rest[len(kind) + 1:].removesuffix(".json")
            rest = f"{kind}/{tag('forge:' + head)[2:]}.json"
    return pathlib.Path("data", ns, rest), kind


def convert(old, new, notes):
    count = 0
    for f in sorted(p for p in old.rglob("*") if p.is_file()):
        rel = f.relative_to(old); to, kind = place(rel); target = new / to
        target.parent.mkdir(parents=True, exist_ok=True)
        if rel.as_posix() == "pack.mcmeta":
            o = json.loads(f.read_text("utf-8")); o["pack"]["pack_format"] = DATA_FORMAT; o["pack"].pop("supported_formats", None)
            target.write_text(json.dumps(o, indent=2, ensure_ascii=False) + "\n", "utf-8", newline="\n")
        elif f.suffix == ".json":
            text = f.read_text("utf-8"); o = json.loads(text); mine = []
            done = walk(o, mine, to.with_suffix("").as_posix().replace("data/", "", 1), kind=kind)
            notes += [f"{rel.as_posix()}: {n}" for n in mine]
            if done == o: target.write_bytes(f.read_bytes())
            else:
                indent = next((len(m[1]) for m in [re.search(r"\n( +)\S", text)] if m), None)
                target.write_text(json.dumps(done, indent=indent, ensure_ascii=False) + ("\n" if text.endswith("\n") else ""), "utf-8", newline="\n"); count += 1
        else: shutil.copyfile(f, target)
    return count


if __name__ == "__main__":
    if len(sys.argv) != 3: raise SystemExit(__doc__)
    old, new = map(pathlib.Path, sys.argv[1:])
    if not (old / "data").is_dir(): raise SystemExit(f"{old} has no data folder")
    if new.exists() and any(new.iterdir()): raise SystemExit(f"{new} is not empty")
    notes = []
    changed = convert(old, new, notes)
    report = f"{changed} files changed, {len(notes)} notes\n" + "".join(n + "\n" for n in sorted(set(notes)))
    (new / "conversion-report.txt").write_text(report, "utf-8", newline="\n")
    print(report, end="")
