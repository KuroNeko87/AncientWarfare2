#!/usr/bin/env python3
"""Writes docs/wiki/Building-Packs.md and docs/structure-library.csv from media/structure_library.zip, so that they cannot tell anything else.

usage: library_reference.py [--check]
"""
import csv
import io
import json
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = 'data/ancientwarfare/aw_library/'
ABOUT = {
    'nations': ('Castles, villages, farms and camps of the great factions', 'AWNation…'),
    'powers': ('Seats of the powers: undead, demons, wizards, vampires', 'AWPower…'),
    'tribes': ('Camps and villages of the tribes', 'AWTribal…'),
    'wonders': ('Very large and very rare', 'AWWonders'),
    'mod_lairs': ('Made for creatures of other mods of 1.12.2, which is why the packs have their names. In 1.12.2 they came only with those mods. Here stand-ins live in them, see [replacement rules](../datapack-reference.md)', 'Mod…'),
    'monsters': ('Dungeons and lairs of ordinary monsters', 'Monster…'),
    'ocean': ('Islands, ships, what lies on the sea floor', 'Ocean…'),
    'ruins': ('Ruins in deserts and swamps', 'Ruins…'),
    'survival': ('Huts, bridges, balloons, airships', 'Survival…'),
    'towns': ('Houses, walls and squares that towns are made of. Until there are towns they only come by themselves where the table says so, but can be placed and built', 'towns/…'),
}


def main():
    z = zipfile.ZipFile(ROOT / 'media/structure_library.zip')
    categories = {}
    rows = []
    for name in sorted(z.namelist()):
        if not name.endswith('.json'):
            continue
        category, pack = name[len(FOLDER):-5].split('/')
        buildings = json.loads(z.read(name))['buildings']
        wild, plans, territories = 0, 0, set()
        for b, d in buildings.items():
            assert f'{name[:-5]}/{b}.awb' in z.NameToInfo, b
            w = d.get('worldgen', {})
            comes = bool(w.get('enabled')) and w.get('weight', 0) > 0
            plan = bool(d.get('construction', {}).get('enabled'))
            wild += comes
            plans += plan
            if comes:
                territory = w.get('territory', d.get('faction', '')) or 'generic'
                territories.add('any' if territory == 'generic' else territory)
            rows.append([category, pack, f'ancientwarfare:{pack}/{b}', d.get('title', ''), d.get('author', ''), 'x'.join(map(str, d['tiles']['size'])), d.get('faction', ''),
                         'yes' if comes else 'no', 'yes' if plan else 'no', w.get('territory', ''), w.get('weight', '') if comes else '', w.get('terrain', '') if comes else ''])
        categories.setdefault(category, []).append((pack, len(buildings), wild, plans, sorted(territories)))
    assert categories.keys() == ABOUT.keys(), categories.keys()
    out = [f'# Building packs', '',
           f'Ancient Warfare brings all {len(rows):,} buildings of 1.12.2, in {sum(map(len, categories.values()))} packs and {len(categories)} categories. All are switched on. '
           f'{sum(r[7] == "yes" for r in rows)} of them come into new land [by themselves](World-Generation.md), the others are parts of towns or were never meant to. Every single one is listed in [structure-library.csv](../structure-library.csv). '
           'This page is written by `tools/library_reference.py`.', '',
           'Most were built by Mohawky, the others by many builders who allowed their use in this mod: [who they are](../structure-credits.md).', '',
           '## Choosing', '',
           'Everything is in `config/ancientwarfare-library-common.toml`, one file for all worlds of the game or server. `/aw structure packs` shows what is used.', '',
           '| I want | Setting | From when |', '|---|---|---|',
           '| none of these buildings | `library.use_built_in_packs = false` | `/reload`, or loading a world |',
           '| no towers, ships, … at all | `library.categories.<category> = false` | the same |',
           '| not this pack | `library.packs.<category>.<pack> = false` | the same |',
           '| not these buildings | `library.excluded_structures = ["ancientwarfare:awtribal_kong/some_name", "*dragon*"]` | the same |',
           '| not a pack somebody else made | `library.disabled_other_packs = ["namespace:pack"]` | the same |',
           '| a category or pack more or less often | `frequency.categories.<category>`, `frequency.packs.<category>.<pack>`: 2 is twice as often as others that could stand there, 0 never | at once |',
           '| one building, or a pack of others, more or less often | `frequency.others = ["namespace:pack=0.5", "ancientwarfare:pack/name=3"]` | at once |',
           '| more or fewer buildings of a faction | `frequency.territories = ["empire=0.5"]` | at once |',
           '| more or fewer buildings altogether | `worldgen.generation_chance` in `ancientwarfare-structure-server.toml` | at once |', '',
           '**No setting here needs a restart of the game.**', '',
           '**Worlds you have already.** Settings only count for land that is new. Buildings that stand stay as they are, also those of packs you switch off, and what was being built is finished. The ids of buildings do not depend on settings or categories and will not change. '
           'A pack that is off is not opened, takes no memory and is not thought of when land is made; its buildings are not offered in lists either.', '',
           '**Frequency 0 or off?** With frequency 0 a building does not come by itself, but can still be placed and built. Off, it is gone from the lists.', '',
           '## Adding packs', '',
           'Put a datapack, as folder or zip with its `pack.mcmeta`, into `config/ancientwarfare/structure_packs/`. It is there in every world, old and new, without touching the worlds: made for modpacks. An ordinary datapack in a world works the same. How to write one: [for authors](../building-authoring.md#a-pack-of-your-own). '
           'In 1.12.2 the folder was `config/ancientwarfare/structures/included`, with `.aws` files; [convert](../building-authoring.md#commands) these.', '',
           'A datapack can also replace one of the buildings below: with a file of the same id it comes first.', '', '## The packs', '',
           'Come by themselves: how many of the pack do. Plans: how many players can draw at a drafting station and build. Territories: whose land they stand in; "any" stands anywhere.', '']
    for category, packs in categories.items():
        text, old = ABOUT[category]
        out += [f'### `{category}`', '', f'{text}. {len(packs)} pack{"s" * (len(packs) > 1)}, {sum(p[1] for p in packs)} buildings. Folders in 1.12.2: `{old}`', '', '| Pack | Buildings | Come by themselves | Plans | Territories |', '|---|---|---|---|---|']
        out += [f'| `{p}` | {n} | {w} | {b} | {", ".join(t)} |' for p, n, w, b, t in packs] + ['']
    table = io.StringIO()
    w = csv.writer(table, lineterminator='\n')
    w.writerow('category pack id title author size faction comes_by_itself plan territory weight terrain'.split())
    w.writerows(rows)
    for path, text in ((ROOT / 'docs/wiki/Building-Packs.md', '\n'.join(out)), (ROOT / 'docs/structure-library.csv', table.getvalue())):
        if '--check' in sys.argv:
            if not path.exists() or path.read_text('utf-8') != text:
                raise SystemExit(f'{path.name} is out of date')
        else:
            path.write_text(text, encoding='utf-8', newline='\n')
    print(f'{len(rows)} buildings in {sum(map(len, categories.values()))} packs')


main()
