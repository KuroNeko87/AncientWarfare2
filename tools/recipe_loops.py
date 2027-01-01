#!/usr/bin/env python3
"""Goods that can be made for less than a trader of a faction pays for them, from things that traders sell.

usage: recipe_loops.py [--names names.txt] <jar, zip or folder with data/> ...
Later sources win over earlier ones, as datapacks do. Every recipe counts that names its ingredients and what comes out in one of the usual ways;
time, fuel and research cost nothing here, and things that no trader sells cannot be had. So what it finds is a question, not yet a mistake.
"""
import collections
import json
import pathlib
import re
import sys
import zipfile

import trade_loops

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"


def files(source):
    path = pathlib.Path(source)
    if path.is_dir():
        for f in path.rglob("*.json"):
            yield f.relative_to(path).as_posix(), f.read_bytes()
    else:
        with zipfile.ZipFile(path) as z:
            for n in z.namelist():
                if n.startswith("data/") and n.endswith(".json"):
                    yield n, z.read(n)


def full(i):
    return i if ":" in i else "minecraft:" + i


class Data:
    def __init__(self, sources):
        self.recipes, self.tags = {}, collections.defaultdict(list)
        for source in sources:
            for name, raw in files(source):
                m = re.fullmatch(r"data/([^/]+)/(recipe|tags/item)/(.+)\.json", name)
                if not m:
                    continue
                try:
                    d = json.loads(raw.decode("utf-8-sig"))
                except ValueError:
                    continue
                if m[2] == "recipe":
                    self.recipes[f"{m[1]}:{m[3]}"] = d
                else:
                    tag = f"{m[1]}:{m[3]}"
                    self.tags[tag] = ([] if d.get("replace") else self.tags[tag]) + [v if isinstance(v, str) else v.get("id", "") for v in d.get("values", [])]

    def tagged(self, tag, seen=()):
        if tag in seen:
            return
        for v in self.tags.get(tag, ()):
            if v.startswith("#"):
                yield from self.tagged(full(v[1:]), (*seen, tag))
            else:
                yield full(v)

    def choices(self, i):
        """The things an ingredient takes, and how many."""
        if isinstance(i, str):
            return (set(self.tagged(full(i[1:]))) if i.startswith("#") else {full(i)}), 1
        if isinstance(i, list):
            return set().union(*(self.choices(x)[0] for x in i)) if i else set(), 1
        if not isinstance(i, dict):
            return set(), 1
        count = i.get("count", 1) if isinstance(i.get("count", 1), (int, float)) else 1
        if "item" in i and isinstance(i["item"], str):
            return {full(i["item"])}, count
        if "tag" in i:
            return set(self.tagged(full(i["tag"]))), count
        for k in ("ingredient", "base", "children"):
            if k in i:
                return self.choices(i[k])[0], count
        return set(), count

    def made(self, d):
        """(ingredients, result, count) of a recipe, or nothing."""
        out = d.get("result", d.get("output", d.get("results")))
        for o in out if isinstance(out, list) else [out]:
            if isinstance(o, str):
                o = {"id": o}
            if not isinstance(o, dict):
                continue
            if isinstance(o.get("item"), dict):
                o = {**o["item"], "count": o.get("count", o["item"].get("count", 1))}
            name = o.get("id", o.get("item"))
            if not isinstance(name, str) or o.get("components"):
                continue
            if "pattern" in d and isinstance(d.get("key"), dict):
                used = [d["key"][c] for c in "".join(d["pattern"]) if c != " " and c in d["key"]]
            elif isinstance(d.get("ingredients"), list):
                used = d["ingredients"]
            elif "ingredient" in d:
                used = [d["ingredient"]]
            elif d.get("type", "").endswith("smithing_transform"):
                used = [d.get("template"), d.get("base"), d.get("addition")]
            else:
                continue
            used = [u for u in used if u]
            if used:
                chance = o.get("chance", 1)
                yield used, full(name), o.get("count", 1) * (chance if isinstance(chance, (int, float)) else 1)


def main():
    args = sys.argv[1:]
    here = frozenset()
    if args and args[0] == "--names":
        here = frozenset(pathlib.Path(args[1]).read_text("utf-8").split())
        args = args[2:]
    table = trade_loops.rules()
    price, pays = {}, {}
    for file in sorted((ROOT / "data/ancientwarfarenpc/aw_trades").rglob("*.json")):
        for offer in json.loads(file.read_text("utf-8"))["offers"]:
            for best, paid, goods, better in ((price, offer["price"], offer["goods"], min), (pays, offer["goods"], offer["price"], max)):
                value = trade_loops.money(paid)
                if value and len(goods) == 1:
                    name, components = trade_loops.key(goods[0], table, here)
                    if components == "{}":
                        each = (value / (1 if isinstance(goods[0], str) else goods[0].get("count", 1)), file.stem)
                        best[name] = better(best.get(name, each), each)
    data = Data([*args, ROOT])
    made = [(k, *m) for k, d in data.recipes.items() for m in data.made(d)]
    cost = {k: (v[0], "bought from " + v[1]) for k, v in price.items()}
    for _ in range(12):
        changed = False
        for name, used, result, count in made:
            total = 0.0
            for u in used:
                options, n = data.choices(u)
                cheapest = min((cost[o][0] for o in options if o in cost), default=None)
                if cheapest is None:
                    break
                total += cheapest * n
            else:
                if count and total / count < cost.get(result, (1e9,))[0] - 1e-9:
                    cost[result] = (total / count, name)
                    changed = True
        if not changed:
            break
    print(f"{len(data.recipes)} recipes, {len(price)} goods sold for coins, {len(pays)} bought.")
    found = [(pays[k][0] - cost[k][0], k) for k in pays if k in cost and cost[k][0] < pays[k][0] - 1e-9 and not cost[k][1].startswith("bought")]
    for gain, k in sorted(found, reverse=True):
        d = data.recipes[cost[k][1]]
        print(f"  {k}: {cost[k][0]:.2f} copper by {cost[k][1]}, {pays[k][1]} pays {pays[k][0]:.2f}; from {[sorted(data.choices(u)[0] & set(cost), key=lambda o: cost[o][0])[:1] for m in data.made(d) for u in m[0]][:9]}")
    print(f"{len(found)} can be made for less than somebody pays.")


if __name__ == "__main__":
    main()
