#!/usr/bin/env python3
"""Goods that one trader sells for less than another pays, in the built-in trade lists.

usage: trade_loops.py [--check] [names.txt]
Compares the lists as they were written for 1.12.2 with the same after the replacement rules, without any other mod, or with the items named in
names.txt, one id per line. Circles that the original had are its own; --check fails when a replacement makes a new one.
"""
import collections
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data"
VALUE = {"copper": 1, "silver": 9, "gold": 81}


def rules():
    found = json.loads((ROOT / "ancientwarfare/aw_replacements/legacy/item.json").read_text("utf-8"))["rules"]
    found.sort(key=lambda r: (-r.get("priority", -100), "*" in r["original"], -len(r["original"])))  # as Replacements.java does
    return [(re.compile(".*".join(map(re.escape, r["original"].split("*")))), r) for r in found]


def key(item, table, here):
    """What the item is here. None for the table: what it was."""
    name = item if isinstance(item, str) else item["item"]
    components = item.get("components", {}) if isinstance(item, dict) else {}
    if table is None or name.startswith(("minecraft:", "ancientwarfare")) or name in here:
        return name, json.dumps(components)
    for pattern, rule in table:
        data = rule.get("original_properties", {})
        if pattern.fullmatch(name) and all(f'{k.split(".")[-1]}:"{v}"' in components.get("minecraft:custom_data", "") for k, v in data.items()):
            known = [o["id"] for o in rule.get("replacements", []) if o["id"] in here]
            return (known or [rule["fallback"]])[0], "{}"
    return name, json.dumps(components)


def money(side):
    total = 0
    for item in side:
        if isinstance(item, str) or item["item"] != "ancientwarfarenpc:coin":
            return None
        total += VALUE[item["components"]["ancientwarfarenpc:metal"]] * item.get("count", 1)
    return total


def circles(table, here=frozenset()):
    sold, bought = collections.defaultdict(list), collections.defaultdict(list)
    for file in sorted((ROOT / "ancientwarfarenpc/aw_trades").rglob("*.json")):
        for offer in json.loads(file.read_text("utf-8"))["offers"]:
            for to, paid, goods in ((sold, offer["price"], offer["goods"]), (bought, offer["goods"], offer["price"])):
                value = money(paid)
                if value and len(goods) == 1:
                    count = 1 if isinstance(goods[0], str) else goods[0].get("count", 1)
                    to[key(goods[0], table, here)].append((value / count, file.stem))
    return {k[0]: (min(sold[k]), max(bought[k])) for k in set(sold) & set(bought) if min(sold[k])[0] < max(bought[k])[0]}, {k: key(k, table, here)[0] for k in {k[0] for k in sold} | {k[0] for k in bought}}


def main():
    args = [a for a in sys.argv[1:] if a != "--check"]
    here = frozenset(pathlib.Path(args[0]).read_text("utf-8").split()) if args else frozenset()
    table = rules()
    old, _ = circles(None)
    now, _ = circles(table, here)
    own = {key(name, table, here)[0] for name in old}
    fresh = {k: v for k, v in now.items() if k not in own}
    print(f"{len(old)} goods were sold for less than somebody else pays in 1.12.2, {len(now)} are now, {len(fresh)} of them by replacement.")
    for name, (low, high) in sorted(fresh.items()):
        print(f"  {name}: sold for {low[0]:.2f} copper by {low[1]}, bought for {high[0]:.2f} by {high[1]}")
    if "--check" in sys.argv and fresh:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
