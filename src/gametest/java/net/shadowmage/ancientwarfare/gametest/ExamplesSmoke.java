package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.construction.ConstructionSiteBlockEntity;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import java.util.List;

/** Pictures of the people, the example buildings and the construction screens. */
class ExamplesSmoke {
	private static BlockPos home;

	private static BlockPos at(int x, int z) {
		return home.offset(x, 0, z);
	}

	private static void look(Minecraft mc, double x, double y, double z, BlockPos to) {
		ClientSmoke.server(mc, p -> {
			p.teleportTo(p.serverLevel(), home.getX() + x, home.getY() + y, home.getZ() + z, 0, 0);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(to));
		});
	}

	private static void run(ServerLevel level, BlockPos at, String command) {
		level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withPosition(Vec3.atBottomCenterOf(at)), command);
	}

	private static void person(ServerLevel level, NpcRole role, String faction, BlockPos pos) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "ancientwarfarenpc:faction." + role.key());
		tag.putString("factionName", faction);
		EntityType.create(tag, level).ifPresent(e -> {
			e.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0, 0);
			((Mob) e).finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.COMMAND, null);
			((Mob) e).setNoAi(true);
			e.setYHeadRot(0);
			level.addFreshEntity(e);
		});
	}

	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				home = mc.player.blockPosition().offset(300, 0, 0).atY(-60);
				mc.setScreen(null);
				look(mc, 7.5, 2, 11, at(7, 3));
				ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.CREATIVE);
					p.getInventory().clearContent();
					int i = 0;
					for (NpcRole role : NpcRole.values()) {
						person(p.serverLevel(), role, "empire", at(i, 4));
						i++;
					}
					i = 0;
					for (String faction : List.of("norska", "orc", "elf", "dwarf", "undead", "demon", "hobbit", "lizardman", "pirate", "zamurai", "coven", "giant", "gremlin", "vampire", "xoltec")) {
						person(p.serverLevel(), i % 3 == 0 ? NpcRole.LEADER : i % 3 == 1 ? NpcRole.SOLDIER : NpcRole.ARCHER, faction, at(i++, 0));
					}
				});
			}
			case 60 -> ClientSmoke.shot(mc, "17_people");
			case 65 -> look(mc, 3.5, 1, 7.5, at(3, 4).above());
			case 80 -> ClientSmoke.shot(mc, "18_people_close");
			case 85 -> look(mc, 100, 16, 26, at(116, -6).above(5));
			case 100 -> ClientSmoke.server(mc, p -> {
				run(p.serverLevel(), at(108, 0), "aw structure place aw_watchtower:watchtower ~ ~ ~");
				run(p.serverLevel(), at(125, 0), "aw structure place aw_faction_farm:farm ~ ~ ~");
			});
			case 125 -> ClientSmoke.shot(mc, "19_watchtower_and_farm");
			case 130 -> look(mc, 224, 30, 14, at(250, -20));
			case 150 -> ClientSmoke.server(mc, p -> run(p.serverLevel(), at(250, 0), "function aw_settlement:small"));
			case 190 -> ClientSmoke.shot(mc, "20_settlement");
			case 195 -> look(mc, 250, 3, 14, at(250, 0).above(3));
			case 215 -> ClientSmoke.shot(mc, "21_settlement_gate");
			case 216 -> look(mc, 362, 40, 12, at(400, -30));
			case 240 -> ClientSmoke.server(mc, p -> run(p.serverLevel(), at(400, 0), "function aw_settlement:large"));
			case 280 -> ClientSmoke.shot(mc, "22_large_settlement");
			case 285 -> {
				look(mc, 520, 0, 4, at(520, 1).above());
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					level.setBlock(at(520, 1), AWStructureRegistries.DRAFTING_STATION.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
				});
			}
			case 305 -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at(520, 1)), Direction.SOUTH, at(520, 1), false));
			case 320 -> PacketDistributor.sendToServer(new AWStructureNetwork.DraftAction(at(520, 1), AWStructureNetwork.Draft.SELECT, "aw_faction_farm:farm"));
			case 335 -> {
				ClientSmoke.shot(mc, "23_drafting");
				PacketDistributor.sendToServer(new AWStructureNetwork.DraftAction(at(520, 1), AWStructureNetwork.Draft.DRAW, "aw_faction_farm:farm"));
			}
			case 345 -> {
				ClientSmoke.shot(mc, "23b_drawn");
				ClientSmoke.check(mc.player.getInventory().contains(new ItemStack(AWStructureRegistries.CONSTRUCTION_PLAN.get())) || mc.player.getInventory().items.stream()
						.anyMatch(s -> s.is(AWStructureRegistries.CONSTRUCTION_PLAN.get())), "a plan was drawn");
				mc.setScreen(null);
				look(mc, 516, 7, 14, at(516, -8));
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					BlockPos site = at(510, 6);
					level.setBlock(site.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
					ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(site.east());
					for (int i = 0; i < 9; i++) {
						chest.setItem(i, new ItemStack(i < 7 ? Items.DIRT : i == 7 ? Items.COBBLESTONE : Items.OAK_PLANKS, 64));
					}
					level.setBlock(site, AWStructureRegistries.CONSTRUCTION_SITE.get().defaultBlockState(), Block.UPDATE_ALL);
					try {
						var farm = Buildings.all().get(ResourceLocation.fromNamespaceAndPath("aw_faction_farm", "farm"));
						Spot spot = ConstructionSiteBlockEntity.spot(level, farm, site, Direction.NORTH, Mirror.NONE);
						ClientSmoke.check(spot.rotation() == Rotation.NONE, "the entrance faces the site");
						((ConstructionSiteBlockEntity) level.getBlockEntity(site)).begin(p, new BuildPlan(level, farm, spot));
					}
					catch (java.io.IOException e) {
						ClientSmoke.check(false, "farm: " + e);
					}
				});
			}
			case 420 -> {
				ClientSmoke.shot(mc, "24_construction");
				look(mc, 511, 0, 9, at(510, 6));
			}
			case 435 -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at(510, 6)), Direction.SOUTH, at(510, 6), false));
			case 450 -> ClientSmoke.shot(mc, "25_site_screen");
			case 455 -> {
				mc.setScreen(null);
				look(mc, 616, 6, 16, at(616, 0).above(2));
				ClientSmoke.server(mc, p -> {
					int x = 600;
					for (net.shadowmage.ancientwarfare.structure.gate.GateType type : net.shadowmage.ancientwarfare.structure.gate.GateType.values()) {
						var gate = net.shadowmage.ancientwarfare.structure.gate.GateEntity.create(p.serverLevel(), type, at(x, 0), at(x + 3, 0).above(3), Direction.SOUTH);
						p.serverLevel().addFreshEntity(gate);
						x += 5;
					}
				});
			}
			case 475 -> {
				ClientSmoke.shot(mc, "26_gates_closed");
				ClientSmoke.server(mc, p -> p.serverLevel().getEntitiesOfClass(net.shadowmage.ancientwarfare.structure.gate.GateEntity.class, new net.minecraft.world.phys.AABB(at(616, 0)).inflate(40)).forEach(g -> g.toggle()));
			}
			case 515 -> ClientSmoke.shot(mc, "27_gates_moving");
			case 660 -> {
				ClientSmoke.shot(mc, "28_gates_open");
				return true;
			}
			default -> {}
		}
		return false;
	}
}
