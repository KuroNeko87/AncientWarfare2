#!/usr/bin/env python3
"""Source of truth for the built-in legacy replacement rules.

Each entry:  legacy id = options | fallback | note
  options   "mod:id" or "mod:id*weight", space separated, best first; "{prop=value}" sets block state
  "same"    the mod still exists and only the id or a property changed

usage: legacy_replacements.py <registry.json> <templates.json> <foreign.json> <port checkout> [runtime.json]
registry.json holds the ids read from the current mod jars. The script stops if a target is in neither the jars nor the port.
"""
import collections
import pathlib
import csv
import json
import os
import re
import sys

BLOCKS = """
ebwizardry:crystal_flower = hexalia:celestial_bloom*600 hexalia:spirit_bloom*300 minecraft:allium*90 iceandfire:frost_lily*5 iceandfire:fire_lily*3 iceandfire:lightning_lily*2 | allium | Directive section 5. The lilies of dragons stay rare where Hexalia is missing
eplus:advanced_table = @enchanting enchantinginfuser:enchanting_infuser | enchanting_table | Use enchantinginfuser:advanced_enchanting_infuser in high-tier structures by datapack
ebwizardry:arcane_workbench = @enchanting irons_spellbooks:inscription_table | lectern | Two blocks wide; the fallback is used where the second half has no room
ebwizardry:crystal_ore = @valuable amethyst_block | stone | Legacy ore was mostly decoration here
ebwizardry:runestone = twilightforest:violet_castle_rune_brick | chiseled_deepslate |
ebwizardry:runestone_pedestal = irons_spellbooks:pedestal supplementaries:pedestal | chiseled_stone_bricks | Display only; no contents are copied
ebwizardry:magic_light = light{level=15} | light{level=15} |
ebwizardry:transportation_stone = @waystone waystones:waystone{half=lower} | lodestone | Names, owners and activation are never copied
waystones:waystone = same @waystone waystones:waystone | mossy_stone_bricks | base=true/false became half=lower/upper
iceandfire:goldpile = @valuable iceandfire:gold_pile | yellow_carpet | Renamed
iceandfire:silverpile = @valuable iceandfire:silver_pile | light_gray_carpet | Renamed
iceandfire:pixie_house = iceandfire:pixie_house_oak iceandfire:pixie_house_mushroom_red iceandfire:pixie_house_mushroom_brown | lantern | Split into one block per variant
iceandfire:dread_stone_slab = same iceandfire:dread_stone_slab | polished_blackstone_slab | half became type
iceandfire:nest = same iceandfire:nest | hay_block | IaF still ships it
rustic:grape_leaves = same rustic:grape_leaves | oak_leaves{persistent=true} | Unknown old properties are dropped
grimoireofgaia:deco_garden_gnome = same grimoireofgaia:deco_garden_gnome | potted_red_mushroom | type became facing
grimoireofgaia:bust_valkyrie = same grimoireofgaia:bust_valkyrie | chiseled_quartz_block | type became facing
grimoireofgaia:deco_bust_minotaur = grimoireofgaia:bust_minotaur | chiseled_quartz_block | Renamed; type became facing
harvestcraft:pamdragonfruit = pamhc2trees:pamdragonfruit | spore_blossom | The fruit only stays under leaves, and the old buildings use it bare inside stone; a pink flower hangs there instead
harvestcraft:pamcashew = pamhc2trees:pamcashew | hanging_roots | The fruit only stays under leaves, and the old buildings use it bare inside stone; roots hang there instead
harvestcraft:pammaple = pamhc2trees:pammaple | oak_log | Trunk block
harvestcraft:olive_sapling = pamhc2trees:olive_sapling natures_spirit:olive_sapling | oak_sapling |
harvestcraft:pambeancrop = pamhc2crops:pambeancrop farm_and_charm:strawberry_crop | wheat | No bean crop is installed; age is copied when valid
harvestcraft:pamryecrop = pamhc2crops:pamryecrop farm_and_charm:barley_crop | wheat |
harvestcraft:pambarleycrop = pamhc2crops:pambarleycrop farm_and_charm:barley_crop | wheat |
harvestcraft:pamcabbagecrop = pamhc2crops:pamcabbagecrop farmersdelight:cabbages | beetroots |
harvestcraft:pamlettucecrop = pamhc2crops:pamlettucecrop farmersdelight:cabbages farm_and_charm:lettuce_crop | beetroots |
harvestcraft:pampeascrop = pamhc2crops:pampeascrop farmersdelight:cabbages | potatoes | No pea crop is installed
harvestcraft:pamonioncrop = pamhc2crops:pamonioncrop farmersdelight:onions farm_and_charm:onion_crop | carrots |
harvestcraft:pamoatscrop = pamhc2crops:pamoatscrop farm_and_charm:oat_crop | wheat |
harvestcraft:pamcorncrop = pamhc2crops:pamcorncrop farm_and_charm:corn_crop{half=lower} | wheat | Only the bottom half was recorded
harvestcraft:apiary = rustic:apiary beehive | beehive | Bees are not created
harvestcraft:beehive = rustic:beehive bee_nest | bee_nest |
harvestcraft:windygarden = tall_grass{half=lower} | short_grass |
harvestcraft:well = water_cauldron{level=3} | water_cauldron{level=3} |
harvestcraft:chocolatesprinklecake = cake | cake |
comforts:hammock_silver = comforts:hammock_light_gray | light_gray_wool | Silver became light gray in 1.13
zawa:barrel = barrel | barrel |
charm:barrel = barrel | barrel |
zawa:river_stone = twigs:pebble | andesite |
zawa:lion_plush = yellow_wool | yellow_wool |
zawa:steelbar_door = iron_door | iron_door |
zawa:bamboo = bamboo | bamboo |
xreliquary:pedestal = irons_spellbooks:pedestal supplementaries:pedestal | chiseled_stone_bricks | Contents are not copied
xreliquary:pedestal_passive = irons_spellbooks:pedestal supplementaries:pedestal | chiseled_stone_bricks | Contents are not copied
betteranimalsplus:hirschgeistskull_1 = handcrafted:goat_trophy | skeleton_skull |
betteranimalsplus:deerhead_1 = handcrafted:goat_trophy | skeleton_skull |
betteranimalsplus:deerhead_2 = handcrafted:goat_trophy | skeleton_skull |
betteranimalsplus:moosehead_1 = handcrafted:goat_trophy | skeleton_skull |
betteranimalsplus:moosehead_2 = handcrafted:goat_trophy | skeleton_skull |
betteranimalsplus:moosehead_4 = handcrafted:goat_trophy | skeleton_skull |
betteranimalsplus:boarhead_3 = handcrafted:bear_trophy | piglin_head |
betteranimalsplus:bearhead_1 = handcrafted:bear_trophy | skeleton_skull |
betteranimalsplus:bearhead_2 = handcrafted:bear_trophy | skeleton_skull |
betteranimalsplus:wolfhead_1 = handcrafted:wolf_trophy | skeleton_skull |
betteranimalsplus:wolfhead_2 = handcrafted:wolf_trophy | skeleton_skull |
betteranimalsplus:wolfhead_3 = handcrafted:wolf_trophy | skeleton_skull |
betteranimalsplus:wolfhead_6 = handcrafted:wolf_trophy | skeleton_skull |
simplytea:tea_sapling = azalea | azalea |
simplytea:tea_trunk = natures_spirit:maple_log | oak_log |
explorercraft:basalt = basalt | basalt |
explorercraft:cherry_fence_gate = cherry_fence_gate | cherry_fence_gate |
structurize:blockshingle_birch = quark:shingles_stairs mcwroofs:birch_roof | birch_stairs |
structurize:blockshingle_acacia = quark:orange_shingles_stairs mcwroofs:acacia_roof | acacia_stairs |
structurize:blockcactusdoor = jungle_door | jungle_door | Both halves were not always recorded
structurize:blocktimberframe_jungle_horizontalnocap = supplementaries:timber_frame | stripped_jungle_log |
structurize:blocktimberframe_oak_horizontalnocap = supplementaries:timber_frame | stripped_oak_log |
pirates:ghastly_stairs = warped_stairs | warped_stairs |
spookybiomes:ghostly_planks = | birch_planks |
spookybiomes:ghostly_sapling = birch_sapling | birch_sapling |
byg:aspen_sapling = natures_spirit:aspen_sapling | birch_sapling |
futuremc:grindstone = grindstone | grindstone |
minecraftfuture:grindstone = grindstone | grindstone |
biomesoplenty:plant_1 = tall_grass{half=lower} | short_grass | Wild barley
biomesoplenty:mud = mud | mud |
rats:garbage_pile = coarse_dirt | coarse_dirt |
rats:rattrap = oak_pressure_plate | oak_pressure_plate |
rats:rat_hole = oak_planks | oak_planks |
mowziesmobs:painted_acacia_slab = acacia_slab | acacia_slab |
quark:world_stone_bricks = quark:limestone_bricks | stone_bricks | Variant is chosen by the by-variant rules
quark:world_stone_pavement = quark:polished_limestone | polished_andesite |
quark:bark_oak_stairs = oak_stairs | oak_stairs |
quark:bark_oak_slab = oak_slab | oak_slab |
quark:vertical_planks = quark:vertical_oak_planks | oak_planks |
quark:basalt = smooth_basalt | smooth_basalt |
quark:sandstone_new = quark:sandstone_bricks | smooth_sandstone |
quark:marble = calcite | calcite |
quark:slate = deepslate | deepslate |
quark:carved_wood = chiseled_bookshelf | oak_planks |
quark:stained_clay_tiles_cyan_stairs = quark:cyan_shingles_stairs arts_and_crafts:cyan_terracotta_shingle_stairs | prismarine_brick_stairs |
quark:stained_clay_tiles_cyan_slab = quark:cyan_shingles_slab arts_and_crafts:cyan_terracotta_shingle_slab | prismarine_brick_slab |
quark:stained_clay_tiles = quark:cyan_shingles | cyan_terracotta |
quark:smoker = smoker | smoker |
dungeontactics:trap_fire = magma_block | magma_block | Trap is not reproduced
dungeontactics:flower_xp = hexalia:begonia | dandelion |
dungeontactics:flower_ailment = hexalia:astrylis | allium | Wither rose would hurt visitors, so it is not used
dungeontactics:flower_tangle = hexalia:astrylis | azure_bluet |
dungeontactics:flower_bark = hexalia:begonia | orange_tulip |
dungeontactics:flower_fade = hexalia:astrylis | white_tulip |
gemsplusplus:orechrysocolla = @valuable lapis_ore | stone |
gemsplusplus:oreamethyst = @valuable amethyst_block | stone |
gemsplusplus:oremalachite = @valuable copper_ore | stone |
experienceore:experience_ore = @valuable lapis_ore | stone |
bloodmagic:altar = irons_spellbooks:blood_cauldron | cauldron |
rustic:gargoyle = same | stone_brick_wall |
rustic:table_spruce = same | spruce_slab{type=top} |
rustic:table_birch = same | birch_slab{type=top} |
rustic:table_big_oak = same | dark_oak_slab{type=top} |
rustic:chair_birch = same | birch_stairs |
rustic:chair_big_oak = same | dark_oak_stairs |
rustic:deathstalk_mushroom = same | red_mushroom |
rustic:mooncap_mushroom = same | brown_mushroom |
rustic:barrel = same | barrel |
rustic:liquid_barrel = same | barrel |
rustic:brewing_barrel = same | barrel |
rustic:leaves_apple = same | oak_leaves{persistent=true} |
rustic:leaves = same | oak_leaves{persistent=true} |
rustic:vase = same | flower_pot |
rustic:grape_stem = same | oak_fence |
rustic:rope = same | chain |
rustic:log = same | oak_log |
rustic:chili_crop = same | carrots |
rustic:tomato_crop = same | beetroots |
rustic:aloe_vera = same | fern |
rustic:candle = same | candle{lit=true} |
rustic:candle_gold = same | candle{lit=true} |
rustic:beehive = same | bee_nest |
rustic:apiary = same | beehive |
rustic:iron_lantern = same | lantern |
rustic:chandelier = same | lantern{hanging=true} |
rustic:slate = same | deepslate |
rustic:stone_pillar = same | chiseled_stone_bricks |
rustic:chain = same | chain |
rustic:cabinet = same | barrel |
iceandfire:chared_stone = same | blackstone |
iceandfire:chared_cobblestone = same | cobbled_deepslate |
iceandfire:chared_grass = same | coarse_dirt |
iceandfire:chared_dirt = same | coarse_dirt |
iceandfire:chared_gravel = same | gravel |
iceandfire:silver_ore = same | iron_ore |
iceandfire:sapphire_ore = same | lapis_ore |
iceandfire:sapphire_block = same | lapis_block |
iceandfire:ash = same | gravel |
iceandfire:dragonscale_silver = same | light_gray_concrete |
iceandfire:frozen_stone = same | packed_ice |
iceandfire:frozen_cobblestone = same | packed_ice |
iceandfire:frozen_dirt = same | packed_ice |
iceandfire:frozen_grass = same | snow_block |
iceandfire:dragon_ice = same | blue_ice |
iceandfire:dragon_ice_spikes = same | packed_ice |
iceandfire:dread_torch = same | soul_torch |
iceandfire:dread_spawner = same | polished_blackstone |
iceandfire:lectern = same | lectern |
iceandfire:dread_stone = same | blackstone |
iceandfire:dread_stone_tile = same | polished_blackstone |
iceandfire:dread_stone_bricks = same | polished_blackstone_bricks |
iceandfire:dread_stone_bricks_cracked = same | cracked_polished_blackstone_bricks |
iceandfire:dread_stone_bricks_mossy = same | mossy_stone_bricks |
iceandfire:dread_stone_bricks_chiseled = same | chiseled_polished_blackstone |
iceandfire:dread_stone_face = same | chiseled_polished_blackstone |
iceandfire:dread_stone_stairs = same | polished_blackstone_brick_stairs |
iceandfire:dreadwood_planks = same | dark_oak_planks |
iceandfire:dreadwood_planks_lock = same | dark_oak_planks |
iceandfire:dragon_bone_block = same | bone_block |
iceandfire:dragonforge_ice_brick = same | packed_ice |
iceandfire:dragonforge_ice_input = same | packed_ice |
comforts:hammock_white = same | white_wool |
comforts:sleeping_bag_pink = same | pink_carpet |
quark:jasper = same | granite |
quark:limestone = same | calcite |
quark:limestone_wall = same | sandstone_wall |
quark:framed_glass_pane = same | glass_pane |
"""

# state changes for blocks whose id did not change or whose variant property became separate blocks
VALUE_MAPS = {
    "waystones:waystone": {"base": {"true": {"half": "lower"}, "false": {"half": "upper"}}},
    "iceandfire:dread_stone_slab": {"half": {"top": {"type": "top"}, "bottom": {"type": "bottom"}}},
    "grimoireofgaia:deco_garden_gnome": {"type": {d: {"facing": d} for d in ("north", "south", "east", "west")}},
    "grimoireofgaia:bust_valkyrie": {"type": {d: {"facing": d} for d in ("north", "south", "east", "west")}},
    "grimoireofgaia:deco_bust_minotaur": {"type": {d: {"facing": d} for d in ("north", "south", "east", "west")}},
    "quark:bark_oak_slab": {"half": {"top": {"type": "top"}, "bottom": {"type": "bottom"}}},
    "quark:stained_clay_tiles_cyan_slab": {"half": {"top": {"type": "top"}, "bottom": {"type": "bottom"}}},
    "mowziesmobs:painted_acacia_slab": {"half": {"top": {"type": "top"}, "bottom": {"type": "bottom"}}},
}
# (block, property, value) -> options | fallback; tried before the plain rule
VARIANTS = """
quark:world_stone_bricks variant stone_andesite_bricks = | polished_andesite
quark:world_stone_bricks variant stone_basalt_bricks = twigs:smooth_basalt_bricks | polished_blackstone_bricks
quark:world_stone_bricks variant stone_diorite_bricks = | polished_diorite
quark:world_stone_bricks variant stone_granite_bricks = | polished_granite
quark:world_stone_bricks variant stone_jasper_bricks = quark:jasper_bricks | bricks
quark:world_stone_bricks variant stone_marble_bricks = | quartz_bricks
quark:world_stone_bricks variant stone_slate_bricks = | deepslate_bricks
quark:world_stone_pavement variant stone_andesite_pavement = | polished_andesite
quark:sandstone_new variant sandstone_smooth = | smooth_sandstone
quark:jasper variant stone_jasper_smooth = quark:polished_jasper | polished_granite
iceandfire:dread_torch facing east = iceandfire:dread_torch_wall | soul_wall_torch
iceandfire:dread_torch facing west = iceandfire:dread_torch_wall | soul_wall_torch
iceandfire:dread_torch facing north = iceandfire:dread_torch_wall | soul_wall_torch
iceandfire:dread_torch facing south = iceandfire:dread_torch_wall | soul_wall_torch
quark:limestone variant stone_limestone_smooth = quark:polished_limestone | smooth_sandstone
"""
# second half of furniture that spans two blocks; offset is x=right of the block's facing
EXTRA = {"irons_spellbooks:inscription_table": {"any_facing": True, "properties": {"part": "right"},
                                                "extra": [{"offset": [1, 0, 0], "properties": {"part": "left"}}]},
         "waystones:waystone": {}}
EXTRA_FOR = {("ebwizardry:transportation_stone", "waystones:waystone"): {"extra": [{"offset": [0, 1, 0], "properties": {"half": "upper"}}]}}
NO_CONTENTS = {"waystones:waystone", "ebwizardry:arcane_workbench", "xreliquary:pedestal", "xreliquary:pedestal_passive", "bloodmagic:altar",
               "ebwizardry:runestone_pedestal", "ebwizardry:transportation_stone"}

ENTITIES = """
primitivemobs:haunted_tool = dungeons2:animated_weapon ddenizens:animated_weapon mythsandlegends:possessed_armor | vex | The haunted guard (50 health, 11 attack, 10 armor) was one in ten before and is out: no elite instead of something ordinary
primitivemobs:skeleton_warrior = dungeons2:skeleton_warrior ddenizens:skeleton_warrior born_in_chaos_v1:decrepit_skeleton | skeleton | The bone knight (80 health, 8 attack, 8 armor) was one in ten before and is out: no elite instead of something ordinary
primitivemobs:support_creeper = born_in_chaos_v1:phantom_creeper | creeper |
primitivemobs:treasure_slime = alexsmobs:mimicube | slime |
thesummoner:summoner = irons_spellbooks:necromancer illagerinvasion:necromancer | evoker |
vampirism:vampire = same vampirism:vampire ancientwarfarenpc:faction.soldier@vampire | zombie |
vampirism:advanced_vampire = same vampirism:advanced_vampire ancientwarfarenpc:faction.soldier.elite@vampire | vindicator |
mowziesmobs:naga = same mowziesmobs:naga | phantom |
ebwizardry:evil_wizard = irons_spellbooks:pyromancer*50 irons_spellbooks:cryomancer*50 | witch |
ebwizardry:wizard = ancientwarfarenpc:faction.spellcaster irons_spellbooks:apothecarist | wandering_trader | Friendly
ebwizardry:shadow_wraith = twilightforest:wraith iceandfire:ghost ddenizens:shadow | vex |
ebwizardry:frost_sigil = none | none | A spell trap, not a creature
ebwizardry:lightning_sigil = none | none | A spell trap, not a creature
explorercraft:wizard = ancientwarfarenpc:faction.spellcaster | wandering_trader |
mocreatures:werewolf = mowziesmobs:elokosa_howler twilightforest:mist_wolf grimoireofgaia:werecat | wolf | 
primitivemobs:trollager = iceandfire:troll | ravager |
primitivemobs:bewitched_tome = twilightforest:death_tome grimoireofgaia:deathword | vex |
primitivemobs:mimic = grimoireofgaia:mimic | zombie |
primitivemobs:traveling_merchant = ancientwarfarenpc:faction.trader | wandering_trader |
primitivemobs:mother_spider = born_in_chaos_v1:mother_spider | spider |
primitivemobs:baby_spider = born_in_chaos_v1:baby_spider | cave_spider |
primitivemobs:goblin = grimoireofgaia:goblin goblins_tyranny:cave_goblin | zombie |
primitivemobs:dodo = dragnlivestock:o_chicken | chicken |
primitivemobs:flame_spewer = born_in_chaos_v1:firelight | blaze |
primitivemobs:lily_lurker =  | drowned |
primitivemobs:rocket_creeper = | creeper |
primitivemobs:lost_miner = ancientwarfarenpc:faction.civilian.male | villager |
primitivemobs:sheepman = grimoireofgaia:satyress | villager |
primitivemobs:chameleon = dragnreptiles:chameleon | frog |
primitivemobs:grovesprite = iceandfire:pixie | allay |
primitivemobs:harpy = grimoireofgaia:harpy hmag:harpy | phantom |
mod_lavacow:raven = twilightforest:raven fowlplay:raven | parrot |
mod_lavacow:scarecrow = born_in_chaos_v1:pumpkin_dunce ddenizens:headless | husk |
mod_lavacow:mimic = grimoireofgaia:mimic | zombie |
mod_lavacow:banshee = grimoireofgaia:banshee hmag:banshee | vex |
mod_lavacow:zombiemushroom = born_in_chaos_v1:decaying_zombie grimoireofgaia:matango | zombie |
mod_lavacow:undertaker = born_in_chaos_v1:zombie_lumberjack dungeons2:grave_zombie ddenizens:grave_zombie | husk |
mod_lavacow:boneworm = iceandfire:dread_scuttler | silverfish |
mod_lavacow:unburied = born_in_chaos_v1:decaying_zombie dungeons2:grave_zombie ddenizens:grave_zombie | zombie |
mod_lavacow:ptera = alexsmobs:soul_vulture | phantom |
mod_lavacow:undeadswine = | zoglin |
mod_lavacow:foglet = born_in_chaos_v1:restless_spirit iceandfire:ghost ddenizens:shadow | vex |
mod_lavacow:ghostray = iceandfire:ghost | phantom |
mod_lavacow:ithaqua = twilightforest:winter_wolf twilightforest:yeti | stray | Legacy boss replaced with an ordinary mob
mod_lavacow:piranha = naturalist:piranha | pufferfish |
dungeonmobs:dmshrieker =  | none | A shrieking mushroom; use an AW sound block or sculk shrieker where wanted
dungeonmobs:dmhookhorror = iceandfire:dread_beast dungeons2:margoyle ddenizens:margoyle | ravager |
dungeonmobs:dmvampire = vampirism:vampire ancientwarfarenpc:faction.soldier@vampire | vindicator |
dungeonmobs:dmghoul = iceandfire:dread_ghoul born_in_chaos_v1:decaying_zombie dungeons2:ghoul ddenizens:ghoul | husk |
dungeonmobs:dmbeholder = dungeons2:beholder ddenizens:beholder grimoireofgaia:behender | guardian |
dungeonmobs:dmrustmonster = twilightforest:slime_beetle | spider |
dungeonmobs:dmcavefisher = grimoireofgaia:arachne | cave_spider |
dungeonmobs:dmtroll = twilightforest:troll iceandfire:troll | ravager |
dungeonmobs:dmumberhulk = twilightforest:pinch_beetle dungeons2:margoyle ddenizens:margoyle | ravager |
dungeonmobs:dmillithid = irons_spellbooks:cultist | evoker |
dungeonmobs:dmeldermob = grimoireofgaia:creep | vex |
dungeonmobs:dmghost = iceandfire:ghost hmag:ghost ddenizens:shadow | vex |
dungeonmobs:dmrakshasa = grimoireofgaia:werecat | vindicator |
dungeonmobs:dmdestrachan = alexsmobs:skreecher | zombie |
dungeonmobs:dmmanticore = hmag:savagefang grimoireofgaia:gryphon | ravager |
mocreatures:snail = naturalist:snail crittersandcompanions:snail | none |
mocreatures:rat = dungeons2:rat ddenizens:rat naturalist:rat caverns_and_chasms:rat | silverfish |
mocreatures:mouse = faunify:mouse | rabbit |
mocreatures:silverskeleton = born_in_chaos_v1:skeleton_thrasher cataclysm:draugr bones_uprising:skeleton_warrior | stray |
mocreatures:ant = grimoireofgaia:ant naturalist:ant | silverfish |
mocreatures:horsemob = dragnlivestock:o_horse | skeleton_horse |
mocreatures:manticore = hmag:savagefang grimoireofgaia:gryphon | ravager |
mocreatures:cod = dragnlivestock:o_cod | cod |
mocreatures:wraith = twilightforest:wraith iceandfire:ghost ddenizens:shadow | vex |
mocreatures:flamewraith = undead_unleashed:flamebreather | blaze |
mocreatures:crocodile = naturalist:alligator alexsmobs:crocodile | none |
mocreatures:roach = alexsmobs:cockroach | silverfish |
mocreatures:firefly = naturalist:firefly | none |
mocreatures:scorpion = naturalist:jungle_scorpion naturalist:desert_scorpion hmag:scorpion | cave_spider |
mocreatures:fireogre = hmag:ogre iceandfire:troll | ravager |
mocreatures:greenogre = hmag:ogre iceandfire:troll | ravager |
mocreatures:cricket = dragnreptiles:cricket faunify:grasshopper | none |
mocreatures:dragonfly = naturalist:dragonfly crittersandcompanions:dragonfly | none |
mocreatures:bee = dragnlivestock:o_bee | bee |
mocreatures:maggot = born_in_chaos_v1:maggot | silverfish |
mocreatures:wwolf = twilightforest:hostile_wolf | wolf |
mocreatures:crab = naturalist:crab quark:crab friendsandfoes:crab | none |
mocreatures:kitty = | cat |
mocreatures:deer = naturalist:deer environmental:deer twilightforest:deer | goat |
mocreatures:fishy = | tropical_fish |
mocreatures:snake = naturalist:snake alexsmobs:rattlesnake | cave_spider |
mocreatures:butterfly = naturalist:butterfly | none |
mocreatures:komododragon = naturalist:komodo_dragon alexsmobs:komodo_dragon | none |
mocreatures:duck = naturalist:duck environmental:duck | chicken |
mocreatures:fly = alexsmobs:fly | none |
mocreatures:ostrich = naturalist:ostrich alexsmobs:emu | chicken |
mocreatures:mantaray = naturalist:ray hybrid_aquatic:manta_ray | dolphin |
mocreatures:shark = naturalist:great_white_shark alexsmobs:hammerhead_shark | dolphin |
mocreatures:clownfish = | tropical_fish |
mocreatures:boar = naturalist:boar twilightforest:boar | pig |
betteranimalsplus:crab = naturalist:crab quark:crab friendsandfoes:crab | none |
betteranimalsplus:nautilus = hybrid_aquatic:nautilus | squid |
betteranimalsplus:goose = fowlplay:goose | chicken |
betteranimalsplus:goat = dragnlivestock:o_goat | goat |
betteranimalsplus:shark = naturalist:great_white_shark alexsmobs:hammerhead_shark | dolphin |
betteranimalsplus:pheasant = dragnlivestock:o_chicken | chicken |
betteranimalsplus:turkey = naturalist:turkey | chicken |
betteranimalsplus:horseshoecrab = hybrid_aquatic:horseshoe_crab | none |
betteranimalsplus:jellyfish = naturalist:jellyfish alexsmobs:comb_jelly | squid |
betteranimalsplus:hirschgeist = iceandfire:ghost | evoker | Legacy boss replaced with an ordinary mob
betteranimalsplus:eel_saltwater = hybrid_aquatic:moray_eel | cod | Aquamirae Eel is a 180 health boss-like monster, so it is not used
betteranimalsplus:feralwolf = twilightforest:hostile_wolf | wolf |
familiarfauna:familiarfauna.butterfly = naturalist:butterfly | none |
familiarfauna:familiarfauna.turkey = naturalist:turkey | chicken |
familiarfauna:familiarfauna.deer = naturalist:deer environmental:deer twilightforest:deer | goat |
familiarfauna:familiarfauna.pixie = iceandfire:pixie | allay |
faunanatural:grants_gazelle = alexsmobs:gazelle | goat |
zawa:americanbison = alexsmobs:bison | cow |
zawa:nilehippopotamus = naturalist:hippo | cow |
zawa:greenanaconda = alexsmobs:anaconda | none |
zawa:orca = alexsmobs:orca naturalist:whale | dolphin |
zawa:rattlesnake = alexsmobs:rattlesnake | none |
zawa:marineiguana = dragnreptiles:bearded_dragon | none |
zawa:albatross = alexsmobs:seagull | parrot |
exoticbirds:seagull = alexsmobs:seagull fowlplay:gull | parrot |
exoticbirds:parrot = | parrot |
exoticbirds:water_phoenix = | parrot |
exoticbirds:roadrunner = alexsmobs:roadrunner | chicken |
exoticbirds:owl = fowlplay:hawk | parrot | No owl is installed
owls:owl = fowlplay:hawk | parrot | No owl is installed
reptilemod:largecroc = alexsmobs:crocodile | none |
reptilemod:alligator = naturalist:alligator alexsmobs:caiman | none |
reptilemod:croc = alexsmobs:crocodile | none |
astikorcarts:mobcart = dragnlivestock:livestock_wagon | none | Needs a check that the wagon works without its driver
astikorcarts:cargocart = dragnlivestock:goods_cart | none |
astikorcarts:plowcart = dragnlivestock:plow | none |
eerieentities:cursed_armor = dungeons2:animated_armor ddenizens:animated_armor mythsandlegends:possessed_armor irons_spellbooks:cursed_armor_stand | zombie |
gravestone-extended:gspossessedarmor = dungeons2:animated_armor ddenizens:animated_armor mythsandlegends:possessed_armor irons_spellbooks:cursed_armor_stand | zombie |
gravestone-extended:gsvampirebat = | bat |
gravestone-extended:gsskeletonraider = born_in_chaos_v1:decrepit_skeleton | skeleton |
vampirism:converted_sheep = same vampirism:converted_sheep | sheep |
vampirism:converted_creature = same vampirism:converted_creature | cow |
vampirism:converted_horse = same vampirism:converted_horse | skeleton_horse |
mowziesmobs:foliaath = same mowziesmobs:foliaath | none |
mowziesmobs:frostmaw = same mowziesmobs:frostmaw | polar_bear | World boss; stays only where the original structure had it
mowziesmobs:ferrous_wroughtnaut = same mowziesmobs:ferrous_wroughtnaut dungeons2:animated_armor ddenizens:animated_armor | vindicator | World boss; stays only where the original structure had it
mowziesmobs:grottol = same mowziesmobs:grottol | silverfish |
mowziesmobs:barakoana = mowziesmobs:umvuthana_raptor grimoireofgaia:goblin_feral | pillager | Barakoa were renamed Umvuthana
mowziesmobs:barakoaya = mowziesmobs:umvuthana_crane grimoireofgaia:shaman | witch | Barakoa were renamed Umvuthana
mowziesmobs:barako = mowziesmobs:umvuthi | evoker | Renamed; world boss, stays only where the original structure had it
twilightforest:tower_golem = twilightforest:carminite_golem grimoireofgaia:cobble_golem | vindicator | Renamed
twilightforest:skeleton_druid = same twilightforest:skeleton_druid mobclasses:bogged_venomshot | skeleton |
quark:glass_item_frame = quark:glass_frame | glow_item_frame | Renamed
quark:wraith = same quark:wraith iceandfire:ghost ddenizens:shadow | vex |
rats:rat = naturalist:rat caverns_and_chasms:rat | silverfish |
rats:black_death = irons_spellbooks:necromancer | witch | Legacy boss replaced with an ordinary mob
rats:plague_doctor = irons_spellbooks:apothecarist | wandering_trader |
pirates:mermaid = grimoireofgaia:mermaid | drowned |
dawnoftimebuilder:silkmoth = faunify:silkmoth hexalia:silk_moth | none |
harvestersnight:harvester = born_in_chaos_v1:pumpkinhead | witch |
minefantasyreforged:dragon = none | none | Dragons are never spawned as a stand-in
iceandfire:seaserpent = iceandfire:sea_serpent | guardian | Renamed; a world boss, keep to its original structures
iceandfire:firedragon = iceandfire:fire_dragon | none | Renamed
iceandfire:icedragon = iceandfire:ice_dragon | none | Renamed
iceandfire:if_troll = iceandfire:troll | ravager | Renamed
iceandfire:if_mob_skull = iceandfire:mob_skull | none | Renamed; decoration
iceandfire:if_hydra = iceandfire:hydra | none | Renamed
iceandfire:if_pixie = iceandfire:pixie | allay | Renamed
iceandfire:dragonskull = iceandfire:dragon_skull | none | Renamed; decoration
iceandfire:snowvillager = villager | villager | Removed by IaF; the snowy villager type stands in
iceandfire:cyclops = same iceandfire:cyclops | ravager |
iceandfire:siren = same iceandfire:siren grimoireofgaia:siren | drowned |
iceandfire:gorgon = same iceandfire:gorgon | witch |
iceandfire:dread_ghoul = same iceandfire:dread_ghoul dungeons2:ghoul ddenizens:ghoul | husk |
iceandfire:dread_scuttler = same iceandfire:dread_scuttler | spider |
iceandfire:dread_beast = same iceandfire:dread_beast alexsmobs:froststalker | ravager |
iceandfire:dread_knight = same iceandfire:dread_knight mobclasses:fallen_paladin | wither_skeleton |
iceandfire:dread_thrall = same iceandfire:dread_thrall ddenizens:frost_skeleton | stray |
iceandfire:dread_lich = same iceandfire:dread_lich irons_spellbooks:cryomancer | evoker |
iceandfire:dread_horse = same iceandfire:dread_horse | skeleton_horse |
iceandfire:amphithere = same iceandfire:amphithere | parrot |
iceandfire:hippogryph = same iceandfire:hippogryph | horse |
iceandfire:hippocampus = same iceandfire:hippocampus | dolphin |
grimoireofgaia:butler = | villager |
grimoireofgaia:beholder = grimoireofgaia:behender | guardian |
grimoireofgaia:illager_inquisitor = illagerinvasion:inquisitor irons_spellbooks:magehunter_vindicator | vindicator |
grimoireofgaia:illager_fire = illagerinvasion:firecaller irons_spellbooks:pyromancer | evoker |
grimoireofgaia:harpy_wizard = grimoireofgaia:wizard_harpy | phantom | Renamed
grimoireofgaia:selkie = grimoireofgaia:cecaelia | drowned |
grimoireofgaia:vampire = vampirism:advanced_vampire ancientwarfarenpc:faction.soldier.elite@vampire | witch |
grimoireofgaia:yeti = twilightforest:yeti | polar_bear |
grimoireofgaia:witch = same grimoireofgaia:witch | witch |
grimoireofgaia:trader = same grimoireofgaia:trader | wandering_trader |
grimoireofgaia:centaur = same grimoireofgaia:centaur | horse |
grimoireofgaia:goblin = same grimoireofgaia:goblin | zombie |
grimoireofgaia:goblin_feral = same grimoireofgaia:goblin_feral | zombie |
grimoireofgaia:orc = same grimoireofgaia:orc theorcs:orc_grunt | piglin_brute |
grimoireofgaia:minotaur = same grimoireofgaia:minotaur | ravager |
grimoireofgaia:mimic = same grimoireofgaia:mimic | zombie |
grimoireofgaia:chest = same grimoireofgaia:chest | none |
grimoireofgaia:naga = same grimoireofgaia:naga | drowned |
grimoireofgaia:bone_knight = same grimoireofgaia:bone_knight | wither_skeleton |
grimoireofgaia:gelatinous_slime = same | slime |
grimoireofgaia:mermaid = same | drowned |
grimoireofgaia:gryphon = same | phantom |
grimoireofgaia:sharko = same | drowned |
grimoireofgaia:valkyrie = same | vindicator |
grimoireofgaia:dryad = same | witch |
grimoireofgaia:satyress = same | witch |
grimoireofgaia:siren = same | drowned |
grimoireofgaia:cyan_flower = same | none |
grimoireofgaia:dwarf = same | vindicator |
grimoireofgaia:matango = same | husk |
grimoireofgaia:toad = same | frog |
grimoireofgaia:ant_hill = same | none |
grimoireofgaia:cobble_golem = same | iron_golem |
grimoireofgaia:cobblestone_golem = same | iron_golem |
grimoireofgaia:creep = same | creeper |
grimoireofgaia:cyclops = same | ravager |
grimoireofgaia:flesh_lich = same | evoker |
grimoireofgaia:hunter = same | pillager |
grimoireofgaia:mummy = same | husk |
grimoireofgaia:spriggan = same | vindicator |
"""

ITEMS = """
ebwizardry:spell_book = | book | Spells have no 1:1 match; see BACKLOG M4
ebwizardry:scroll = | paper | Spells have no 1:1 match; see BACKLOG M4
ebwizardry:arcane_tome = irons_spellbooks:arcane_essence | book |
ebwizardry:magic_crystal = irons_spellbooks:arcane_essence | amethyst_shard |
ebwizardry:*_upgrade = irons_spellbooks:upgrade_orb | lapis_lazuli |
ebwizardry:identification_scroll = | paper |
ebwizardry:*bomb = | fire_charge |
ebwizardry:wizard_hat* = irons_spellbooks:wizard_helmet | leather_helmet |
ebwizardry:wizard_robe* = irons_spellbooks:wizard_chestplate | leather_chestplate |
ebwizardry:wizard_leggings* = irons_spellbooks:wizard_leggings | leather_leggings |
ebwizardry:wizard_boots* = irons_spellbooks:wizard_boots | leather_boots |
ebwizardry:*wand* = irons_spellbooks:graybeard_staff | stick |
iceandfire:sapphire_gem = | lapis_lazuli |
comforts:sleeping_bag = comforts:sleeping_bag_red camping:sleeping_bag_red | red_bed |
exoticbirds:phoenix_dust = | blaze_powder |
rustic:fluid_bottle = | beetroot_soup | Something red to drink; what was in it is asked below. Not honey, which traders buy for much more than an ale
rustic:log = rustic:log_olive | oak_log |
rustic:log/1 = rustic:log_ironwood | oak_log |
rustic:planks/1 = rustic:planks_ironwood | oak_planks |
rustic:sapling = rustic:sapling_olive | oak_sapling |
rustic:sapling/1 = rustic:sapling_ironwood | oak_sapling |
rustic:leaves = rustic:leaves_olive | oak_leaves |
rustic:ironwood_slab_item = rustic:ironwood_slab | oak_slab |
forge:bucketfilled/oliveoil = rustic:fluid_bucket_olive_oil | none |
openglider:* = reliable_gliders:glider | none |
biomesoplenty:plant_1* = farm_and_charm:barley | wheat | Wild barley
grimoireofgaia:shield_prop = | shield |
grimoireofgaia:weapon_prop_axe_wood = | wooden_axe |
grimoireofgaia:weapon_prop_sword_gold = | golden_sword |
grimoireofgaia:weapon_prop_sword_wood = | wooden_sword |
grimoireofgaia:weapon_prop* = | iron_sword |
explorercraft:cheese = | bread |
explorercraft:rice_straw = | wheat |
explorercraft:rice_bowl = | mushroom_stew |
explorercraft:leek_bowl = | mushroom_stew |
explorercraft:rice = pamhc2crops:riceitem | wheat |
growthcraft_rice:rice = pamhc2crops:riceitem | wheat |
growthcraft_rice:cultivator = | iron_hoe |
explorercraft:leek = pamhc2crops:leekitem | carrot |
explorercraft:* = | emerald |
harvestcraft:honeycombitem = | honeycomb |
harvestcraft:waxcombitem = | honeycomb |
harvestcraft:grubitem = | rotten_flesh |
harvestcraft:barleyitem = | wheat |
harvestcraft:queenbeeitem = | honeycomb |
harvestcraft:apple_sapling = pamhc2trees:apple_sapling | oak_sapling |
harvestcraft:applepieitem = pamhc2foodcore:applepieitem | bread |
harvestcraft:bakedsweetpotatoitem = pamhc2crops:bakedsweetpotatoitem | bread |
harvestcraft:bakewareitem = pamhc2foodcore:bakewareitem | bowl |
harvestcraft:barleyseeditem = pamhc2crops:barleyseeditem | wheat_seeds |
harvestcraft:beanitem = pamhc2crops:beanitem | bread |
harvestcraft:beanseeditem = pamhc2crops:beanseeditem | wheat_seeds |
harvestcraft:biscuititem = pamhc2foodextended:biscuititem | bread |
harvestcraft:blackpepperitem = pamhc2foodextended:blackpepperitem | bread |
harvestcraft:blueberrypieitem = pamhc2foodextended:blueberrypieitem | bread |
harvestcraft:cabbageitem = pamhc2crops:cabbageitem | bread |
harvestcraft:cabbageseeditem = pamhc2crops:cabbageseeditem | wheat_seeds |
harvestcraft:cherrypieitem = pamhc2foodextended:cherrypieitem | bread |
harvestcraft:chickenpotpieitem = pamhc2foodcore:chickenpotpieitem | bread |
harvestcraft:cinnamonbreaditem = pamhc2foodextended:cinnamonbreaditem | bread |
harvestcraft:cinnamonitem = pamhc2trees:cinnamonitem | bread |
harvestcraft:cinnamonsugardonutitem = pamhc2foodextended:cinnamonsugardonutitem | bread |
harvestcraft:cocoapowderitem = pamhc2foodcore:cocoapowderitem | bread |
harvestcraft:coffeebeanitem = pamhc2crops:coffeebeanitem | bread |
harvestcraft:cornitem = pamhc2crops:cornitem | bread |
harvestcraft:cottonitem = pamhc2crops:cottonitem | string |
harvestcraft:cottonseeditem = pamhc2crops:cottonseeditem | wheat_seeds |
harvestcraft:croissantitem = pamhc2foodextended:croissantitem | bread |
harvestcraft:currypowderitem = pamhc2foodextended:currypowderitem | bread |
harvestcraft:doughitem = pamhc2foodcore:doughitem | bread |
harvestcraft:festivalbreaditem = pamhc2foodextended:festivalbreaditem | bread |
harvestcraft:fishandchipsitem = pamhc2foodcore:fishandchipsitem | bread |
harvestcraft:fishdinneritem = pamhc2foodextended:fishdinneritem | bread |
harvestcraft:fivespiceitem = pamhc2foodextended:fivespiceitem | bread |
harvestcraft:flaxitem = pamhc2crops:flaxitem | string |
harvestcraft:flaxseeditem = pamhc2crops:flaxseeditem | wheat_seeds |
harvestcraft:flouritem = pamhc2foodcore:flouritem | bread |
harvestcraft:friesitem = pamhc2foodcore:friesitem | bread |
harvestcraft:garlicitem = pamhc2crops:garlicitem | bread |
harvestcraft:garlicseeditem = pamhc2crops:garlicseeditem | wheat_seeds |
harvestcraft:gingeritem = pamhc2crops:gingeritem | bread |
harvestcraft:gingersodaitem = pamhc2foodextended:gingersodaitem | bread |
harvestcraft:groundbeefitem = pamhc2foodcore:groundbeefitem | bread |
harvestcraft:groundchickenitem = pamhc2foodcore:groundchickenitem | bread |
harvestcraft:groundcinnamonitem = pamhc2foodextended:groundcinnamonitem | bread |
harvestcraft:groundmuttonitem = pamhc2foodcore:groundmuttonitem | bread |
harvestcraft:groundnutmegitem = pamhc2foodextended:groundnutmegitem | bread |
harvestcraft:groundporkitem = pamhc2foodcore:groundporkitem | bread |
harvestcraft:imitationcrabsticksitem = pamhc2foodextended:imitationcrabsticksitem | bread |
harvestcraft:lavendershortbreaditem = pamhc2foodextended:lavendershortbreaditem | bread |
harvestcraft:leekitem = pamhc2crops:leekitem | bread |
harvestcraft:leekseeditem = pamhc2crops:leekseeditem | wheat_seeds |
harvestcraft:lemon_sapling = pamhc2trees:lemon_sapling | oak_sapling |
harvestcraft:liverandonionsitem = pamhc2foodextended:liverandonionsitem | bread |
harvestcraft:mincepieitem = pamhc2foodextended:mincepieitem | bread |
harvestcraft:mixingbowlitem = pamhc2foodcore:mixingbowlitem | bowl |
harvestcraft:mustardseedsitem = pamhc2crops:mustardseedsitem | bread |
harvestcraft:nutmegitem = pamhc2trees:nutmegitem | bread |
harvestcraft:oatsitem = pamhc2crops:oatsitem | bread |
harvestcraft:oatsseeditem = pamhc2crops:oatsseeditem | wheat_seeds |
harvestcraft:oliveitem = pamhc2trees:oliveitem | bread |
harvestcraft:onionitem = pamhc2crops:onionitem | bread |
harvestcraft:onionseeditem = pamhc2crops:onionseeditem | wheat_seeds |
harvestcraft:pampaperbark = pamhc2trees:pampaperbark | birch_log |
harvestcraft:paperbark_sapling = pamhc2trees:paperbark_sapling | oak_sapling |
harvestcraft:peanutbuttercookiesitem = pamhc2foodextended:peanutbuttercookiesitem | bread |
harvestcraft:peasitem = pamhc2crops:peasitem | bread |
harvestcraft:peasseeditem = pamhc2crops:peasseeditem | wheat_seeds |
harvestcraft:potitem = pamhc2foodcore:potitem | bowl |
harvestcraft:refriedbeansitem = pamhc2foodextended:refriedbeansitem | bread |
harvestcraft:riceitem = pamhc2crops:riceitem | bread |
harvestcraft:riceseeditem = pamhc2crops:riceseeditem | wheat_seeds |
harvestcraft:rootbeerfloatitem = pamhc2foodextended:rootbeerfloatitem | bread |
harvestcraft:ryeitem = pamhc2crops:ryeitem | bread |
harvestcraft:ryeseeditem = pamhc2crops:ryeseeditem | wheat_seeds |
harvestcraft:saltitem = pamhc2foodcore:saltitem | bread |
harvestcraft:shepardspieitem = pamhc2foodextended:shepardspieitem | bread |
harvestcraft:skilletitem = pamhc2foodcore:skilletitem | bowl |
harvestcraft:softpretzelitem = pamhc2foodcore:softpretzelitem | bread |
harvestcraft:spiceleafitem = pamhc2crops:spiceleafitem | bread |
harvestcraft:spiceleafseeditem = pamhc2crops:spiceleafseeditem | wheat_seeds |
harvestcraft:strawberrypieitem = pamhc2foodextended:strawberrypieitem | bread |
harvestcraft:sugarcookieitem = pamhc2foodextended:sugarcookieitem | bread |
harvestcraft:surfandturfitem = pamhc2foodextended:surfandturfitem | bread |
harvestcraft:sweetpotatoitem = pamhc2crops:sweetpotatoitem | bread |
harvestcraft:turnipitem = pamhc2crops:turnipitem | bread |
harvestcraft:whitemushroomitem = pamhc2crops:whitemushroomitem | bread |
harvestcraft:zucchinifriesitem = pamhc2foodextended:zucchinifriesitem | bread |
harvestcraft:hardenedleatheritem = | leather |
harvestcraft:hardenedleatherhelmitem = | leather_helmet |
harvestcraft:hardenedleatherchestitem = | leather_chestplate |
harvestcraft:hardenedleatherleggingsitem = | leather_leggings |
harvestcraft:hardenedleatherbootsitem = | leather_boots |
harvestcraft:wovencottonitem = | white_wool |
harvestcraft:beetsoupitem = | beetroot_soup |
harvestcraft:*rawitem = | cod | Fish
harvestcraft:*seeditem = | wheat_seeds |
harvestcraft:* = | bread | Foods without a listed match become bread so provisions stay edible
xreliquary:* = | glowstone_dust |
dungeontactics:iron_knife = farmersdelight:iron_knife | iron_sword |
dungeontactics:iron_cutlass = | iron_sword |
dungeontactics:iron_glaive = | iron_sword |
dungeontactics:*_shield = | shield |
dungeontactics:* = | string |
zawa:fur = | leather |
zawa:thick_fur = | leather |
zawa:reptile_hide = | leather |
zawa:* = | bone |
spartanweaponry:*diamond = | diamond_sword |
spartanweaponry:*gold = | golden_sword |
spartanweaponry:* = | iron_sword |
spartanshields:* = | shield |
gemsplusplus:* = | amethyst_shard |
betteranimalsplus:*egg = | egg |
betteranimalsplus:goatmilk = | milk_bucket |
betteranimalsplus:goatcheese = dragnlivestock:cheese | bread |
betteranimalsplus:turkey*raw = wildernature:turkey_meat | chicken |
betteranimalsplus:pheasantraw = | chicken |
betteranimalsplus:* = | leather |
mod_lavacow:* = | rotten_flesh |
mocreatures:* = | leather |
simplytea:* = | sugar |
ebwizardry:* = | paper |
rustic:wildberries = | sweet_berries |
rustic:grape_stem = | vine |
rustic:tomato = | beetroot |
rustic:bee = | honeycomb |
rustic:wildberry_bush = | azalea |
rustic:slate = | cobbled_deepslate |
rustic:honeycomb = | honeycomb |
rustic:beeswax = | honeycomb |
rustic:chili_pepper_seeds = | beetroot_seeds |
rustic:apple_seeds = | cherry_sapling |
rustic:ironberries = | glow_berries |
rustic:tomato_seeds = | torchflower_seeds |
rustic:grapes = | melon_slice |
rustic:vase = | flower_pot |
rustic:liquid_barrel = | barrel |
rustic:barrel = | barrel |
rustic:brewing_barrel = | barrel |
rustic:olives = | cocoa_beans |
rustic:chili_pepper = | carrot |
rustic:apiary = | beehive |
rustic:beehive = | bee_nest |
rustic:book = | book |
rustic:marsh_mallow = | sugar |
rustic:crushing_tub = | composter |
rustic:table_ironwood = | dark_oak_slab |
rustic:chair_ironwood = | dark_oak_stairs |
rustic:stairs_ironwood = | dark_oak_stairs |
rustic:ironwood_door = | dark_oak_door |
rustic:fence_ironwood = | dark_oak_fence |
rustic:fence_gate_ironwood = | dark_oak_fence_gate |
rustic:aloe_vera = | cactus |
rustic:*seeds = | wheat_seeds |
rustic:* = | apple |
iceandfire:silver_ingot = | iron_ingot |
iceandfire:silver_nugget = | iron_nugget |
iceandfire:silver_sword = | iron_sword |
iceandfire:armor_silver_metal_helmet = | iron_helmet |
iceandfire:armor_silver_metal_chestplate = | iron_chestplate |
iceandfire:armor_silver_metal_leggings = | iron_leggings |
iceandfire:armor_silver_metal_boots = | iron_boots |
iceandfire:manuscript = | paper |
iceandfire:* = | bone |
grimoireofgaia:* = | emerald |
quark:* = | flint |
silentgems:* = @valuable amethyst_shard | amethyst_shard |
charm:charged_emerald = | emerald |
primitivemobs:goblin_mace = | stone_axe |
minecraftfuture:campfire = | campfire |
minecraftfuture:flowerblue = | cornflower |
minecraftfuture:flowerwhite = | lily_of_the_valley |
minecraftfuture:brick_wall = | brick_wall |
minecraftfuture:stone_brick_wall = | stone_brick_wall |
pirates:compass = | compass |
charm:bound_compass = | compass |
charm:gold_lantern = | lantern |
traverse:fir_planks = | spruce_planks |
solcarrot:food_book = | book |
"""

# Items told apart by their data: "item path value"
ITEM_DATA = """
rustic:fluid_bottle Fluid.FluidName ale = rustic:fluid_bottle_ale | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName alewort = rustic:fluid_bottle_ale_wort | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName ambrosia = rustic:fluid_bottle_ambrosia | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName applejuice = rustic:fluid_bottle_apple_juice | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName cider = rustic:fluid_bottle_cider | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName goldenapplejuice = rustic:fluid_bottle_golden_apple_juice | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName grapejuice = rustic:fluid_bottle_grape_juice | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName honey = rustic:fluid_bottle_honey | honey_bottle |
rustic:fluid_bottle Fluid.FluidName ironberryjuice = rustic:fluid_bottle_ironberry_juice | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName ironwine = rustic:fluid_bottle_iron_wine | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName mead = rustic:fluid_bottle_mead | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName oliveoil = rustic:fluid_bottle_olive_oil | honey_bottle |
rustic:fluid_bottle Fluid.FluidName vantaoil = rustic:fluid_bottle_vanta_oil | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName wildberryjuice = rustic:fluid_bottle_wildberry_juice | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName wildberrywine = rustic:fluid_bottle_wildberry_wine | beetroot_soup |
rustic:fluid_bottle Fluid.FluidName wine = rustic:fluid_bottle_wine | beetroot_soup |
"""

LOOT = """
ebwizardry:chests/wizard_tower = irons_spellbooks:chests/generic_magic_treasure | minecraft:chests/stronghold_library |
ebwizardry:chests/dungeon_additions = irons_spellbooks:chests/generic_magic_treasure | minecraft:chests/simple_dungeon |
ebwizardry:chests/* = irons_spellbooks:chests/generic_magic_treasure | minecraft:chests/simple_dungeon |
ebwizardry:subsets/* = irons_spellbooks:chests/generic_magic_treasure | minecraft:chests/stronghold_library |
iceandfire:fire_dragon_cave = iceandfire:chest/fire_dragon_male_cave | minecraft:chests/simple_dungeon | Renamed
iceandfire:fire_dragon_male_cave = iceandfire:chest/fire_dragon_male_cave | minecraft:chests/simple_dungeon | Renamed
iceandfire:fire_dragon_female_cave = iceandfire:chest/fire_dragon_female_cave | minecraft:chests/simple_dungeon | Renamed
iceandfire:ice_dragon_male_cave = iceandfire:chest/ice_dragon_male_cave | minecraft:chests/simple_dungeon | Renamed
iceandfire:hydra_cave = iceandfire:chest/hydra_cave | minecraft:chests/simple_dungeon | Renamed
iceandfire:cyclops_cave = iceandfire:chest/cyclops_cave | minecraft:chests/simple_dungeon | Renamed
iceandfire:gorgon = | minecraft:chests/simple_dungeon |
advanced-fishing:* = | minecraft:gameplay/fishing |
ancientwarfare:inject/chests/simple_dungeon = | ancientwarfare:chests/inject/simple_dungeon | Recorded under a name that never existed; the table meant is clear
ancientwarfare:inject/chests/village_blacksmith = | ancientwarfare:chests/inject/village_blacksmith | As above
ancientwarfare:inject/chests/abandoned_mineshaft = | ancientwarfare:chests/inject/abandoned_mineshaft | As above
ancientwarfare:inject/chests/desert_pyramid = | ancientwarfare:chests/inject/desert_pyramid | As above
ancientwarfare:inject/chests/jungle_temple = | ancientwarfare:chests/inject/jungle_temple | As above
ancientwarfare:inject/chests/stronghold_corridor = | ancientwarfare:chests/inject/stronghold_corridor | As above
ancientwarfare:chests/bap_village_farm_goose = | ancientwarfare:chests/compat/betteranimalsplus/betteranimalsplus_village_farm_goose | Old name
ancientwarfare:chests/rustic_village_farm_wine = | ancientwarfare:chests/compat/rustic/rustic_village_farm_wine | Old name
ancientwarfare:chests/rustic_village_farm_aloe_vera = | ancientwarfare:chests/compat/rustic/rustic_village_farm_aloe_vera | Old name
minecraft:chests/village_blacksmith = | minecraft:chests/village/village_weaponsmith | Renamed by Mojang in 1.14
"""


KEPT = "still installed under the same id; the fallback is for packs without the mod"


def full(i):
    return i if ":" in i else "minecraft:" + i


def parse_option(text):
    m = re.fullmatch(r"([a-z0-9_.:/-]+)(?:\{([^}]*)\})?(?:\*(\d+))?(?:@([a-z_]+))?", text)
    if not m:
        raise SystemExit("bad option " + text)
    out = {"id": full(m[1])}
    if m[2]:
        out["properties"] = dict(p.split("=") for p in m[2].split(","))
    if m[3]:
        out["weight"] = int(m[3])
    if m[4]:
        out["faction"] = m[4]
    return out


def lines(text):
    for line in text.strip().split("\n"):
        left, right = line.split(" = ", 1) if " = " in line else line.split(" =", 1)
        parts = [p.strip() for p in right.split("|")] + ["", ""]
        yield left.strip(), parts[0].split(), parts[1].split(), parts[2]


def main():
    registry, templates, foreign, port = sys.argv[1:5]
    runtime = json.load(open(sys.argv[5])) if len(sys.argv) > 5 else {}
    reg = json.load(open(registry))
    tpl = json.load(open(templates))
    foreign = json.load(open(foreign))
    blocks = set(reg["blocks"]) | {"minecraft:air", "minecraft:light"}
    entities = {ns + ":" + p for ns, v in reg["ents"].items() for p in v} | set(reg.get("dumped", []))
    own = pathlib.Path(port) / "src/main/resources/data/ancientwarfare/loot_table"
    known = {"block": blocks, "entity": entities, "item": set(reg["items"]), "loot_table": set(reg["loot"]) | {f"ancientwarfare:{f.relative_to(own).with_suffix('').as_posix()}" for f in own.rglob("*.json")}}
    problems, rows = [], []
    counts = {"block": foreign["b"], "entity": foreign["e"], "item": dict(tpl["items"]), "loot_table": dict(tpl["loot"])}

    def build(kind, text, category_dir):
        by_mod = collections.defaultdict(list)
        for legacy, options, fallback, note in lines(text):
            feature = None
            same = False
            opts = []
            for token in options:
                if token == "same":
                    same = True
                elif token.startswith("@"):
                    feature = token[1:]
                else:
                    if token == "none":
                        continue
                    option = parse_option(token)
                    opts.append(option)
            fall = [parse_option(f) for f in fallback]
            fall = [f for f in fall if f["id"] != "minecraft:none"]
            rule = {"original": legacy, "type": kind}
            if same and opts:
                rule["when_present"] = True
            for option in opts:
                mod = option["id"].split(":")[0]
                if kind in known and option["id"] not in known[kind] and mod != "ancientwarfarenpc":
                    problems.append(f"{legacy}: {option['id']} is not in the installed jars")
                    continue
                if feature:
                    option["feature"] = feature
                if legacy in VALUE_MAPS and mod != "minecraft":
                    option["property_map"] = VALUE_MAPS[legacy]
                option.update({k: v for k, v in EXTRA.get(option["id"], {}).items()} if not same else {})
                option.update(EXTRA_FOR.get((legacy, option["id"]), {}))
                rule.setdefault("replacements", []).append(option)
            if fall:
                f = fall[0]
                if legacy in VALUE_MAPS:
                    f["property_map"] = VALUE_MAPS[legacy]
                if kind in known and f["id"] not in known[kind]:
                    problems.append(f"{legacy}: fallback {f['id']} does not exist")
                rule["fallback"] = f["id"] if len(f) == 1 else f
            else:
                rule["fallback"] = "none"
            if kind == "block" and legacy in NO_CONTENTS:
                rule["contents"] = "discard"
            if kind == "block" and "flower" in legacy:
                rule["per"] = "block"
            if kind == "entity":
                rule["per"] = "block"
            if legacy.count("*") == 0 and "weight" not in str(opts) and len(opts) > 1:
                rule["pick"] = "first"
            by_mod[legacy.split(":")[0]].append(rule)
            rows.append((kind, legacy, counts[kind].get(legacy, ""), "" if not same else "same mod, id or state changed" if opts else KEPT,
                         rule.get("replacements", []), rule["fallback"], note))
        return by_mod

    out = {k: build(k, t, k) for k, t in (("block", BLOCKS), ("entity", ENTITIES), ("item", ITEMS), ("loot_table", LOOT))}
    for legacy, options, fallback, note in lines(VARIANTS):
        block, prop, value = legacy.split()
        opts = [parse_option(o) for o in options]
        for o in opts + [parse_option(f) for f in fallback]:
            if o["id"] not in blocks:
                problems.append(f"{legacy}: {o['id']} missing")
        rule = {"original": block, "type": "block", "original_properties": {prop: value}, "when_present": True, "priority": -90}
        if opts:
            rule["replacements"] = opts
        rule["fallback"] = full(fallback[0])
        out["block"][block.split(":")[0]].append(rule)

    for legacy, options, fallback, note in lines(ITEM_DATA):
        item, path, value = legacy.split()
        out["item"][item.split(":")[0]].append({"original": item, "type": "item", "original_properties": {path: value}, "priority": -90,
                                                "replacements": [parse_option(o) for o in options], "fallback": full(fallback[0])})

    root = os.path.join(port, "src/main/resources/data/ancientwarfare/aw_replacements/legacy")
    for d, _, fs in os.walk(root):
        for f in fs:
            if f != "spell.json":  # of convert_npc_data.py
                os.remove(os.path.join(d, f))
    total = 0
    for kind, mods in out.items():
        rules = [rule for mod in mods.values() for rule in mod]
        total += len(rules)
        os.makedirs(root, exist_ok=True)
        with open(os.path.join(root, kind + ".json"), "w", newline="\n") as f:
            json.dump({"priority": -100, "rules": rules}, f, indent=2)
            f.write("\n")

    # matrices
    covered = {(r[0], r[1]) for r in rows}
    for kind, present in (("block", blocks), ("entity", entities)):
        for legacy, n in counts[kind].items():
            if (kind, legacy) in covered:
                continue
            rows.append((kind, legacy, n, "NO RULE", [], "", ""))
            problems.append(f"{kind} {legacy} ({n} templates) has no rule")
    docs = os.path.join(port, "docs")
    facts = runtime.get("entity", {})

    def names(options):
        return "; ".join(o["id"] + (f" ({o['weight']})" if "weight" in o else "") for o in options)

    def fallback_name(f):
        return f if isinstance(f, str) else f["id"]

    def status(kind, row):
        _, legacy, _, state, options, fallback, _ = row
        if state == KEPT:
            return "kept"
        if state == "NO RULE":
            return "missing rule"
        if not options:
            return "vanilla" if fallback != "none" else "removed on purpose"
        waiting = [o for o in options if o["id"].startswith("ancientwarfarenpc:")]
        return "partly waiting for AW NPCs" if waiting else "verified id"

    order = {"block": 0, "entity": 1, "item": 2, "loot_table": 3}
    rows.sort(key=lambda r: (order[r[0]], -(r[2] or 0), r[1]))
    header = ["legacy_id", "templates", "status", "replacements (weight)", "fallback", "notes"]
    with open(os.path.join(docs, "block-replacements.csv"), "w", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(header + ["runtime_check"])
        for r in rows:
            if r[0] == "block":
                w.writerow([r[1], r[2], status("block", r), names(r[4]), fallback_name(r[5]), "; ".join(x for x in (r[3], r[6]) if x),
                            runtime_note(runtime, "block", r)])
    with open(os.path.join(docs, "entity-replacements.csv"), "w", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(header + ["health/attack/size of each option (measured on NeoForge 21.1.269)"])
        for r in rows:
            if r[0] == "entity":
                ids = [o["id"] for o in r[4]] + ([fallback_name(r[5])] if r[5] not in ("", "none") else [])
                if not ids:
                    ids = [r[1]]
                w.writerow([r[1], r[2], status("entity", r), names(r[4]), fallback_name(r[5]), "; ".join(x for x in (r[3], r[6]) if x),
                            "; ".join(f"{i} {facts[i]}" for i in ids if i in facts)])
    with open(os.path.join(docs, "replacement-matrix.csv"), "w", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["type"] + header)
        for r in rows:
            w.writerow([r[0], r[1], r[2], status(r[0], r), names(r[4]), fallback_name(r[5]), "; ".join(x for x in (r[3], r[6]) if x)])
    print(total, "rules;", collections.Counter((r[0], status(r[0], r)) for r in rows))
    for p in problems:
        print("PROBLEM", p)


def runtime_note(runtime, kind, row):
    have = runtime.get(kind)
    if not have:
        return ""
    ids = [o["id"] for o in row[4]] or [row[1]]
    return "; ".join(f"{i} {'registered' if i in have else 'NOT TESTED'}" for i in ids)


if __name__ == "__main__":
    main()
