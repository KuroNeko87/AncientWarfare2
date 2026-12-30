package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties;
import net.shadowmage.ancientwarfare.structure.block.FlagBlock;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;

import java.util.ArrayList;
import java.util.List;

/** Shows every piece of furniture and every container once, and opens a chest and a coffin by hand. */
final class FurnitureSmoke {
	private static BlockPos home;

	private FurnitureSmoke() {}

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

	private static void put(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
		if (state.getBlock() instanceof DecorBlock decor) {
			decor.layout().parts(state).forEach((o, s) -> level.setBlock(pos.offset(o), s, Block.UPDATE_ALL));
		}
	}

	private static void use(Minecraft mc, BlockPos pos) {
		mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
	}

	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				home = mc.player.blockPosition().offset(60, 1, 0).atY(-60);
				mc.setScreen(null);
				look(mc, 12, 9, 22, at(12, 5));
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					int i = 0;
					for (String name : List.of("table", "chair", "bench", "stool", "scissor_seat", "tribal_stool", "tribal_chair", "wooden_throne", "golden_throne", "golden_idol", "fire_pit", "brazier_flame",
							"brazier_ember", "altar_lectern", "altar_sun", "altar_candle", "altar_long_cloth", "altar_short_cloth", "drafting_station", "gravestone", "loot_basket", "urn", "advanced_loot_chest",
							"coin_stack_gold", "orc_totem_2_lit", "goblin_totem_1", "wooden_post", "iron_cage", "gibbet", "stake", "stretching_rack", "totem_part", "decorative_flag", "protection_flag", "advanced_spawner")) {
						BlockState state = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ancientwarfarestructure", name)).defaultBlockState();
						state = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH) : state;
						state = state.hasProperty(BlockStateProperties.LIT) ? state.setValue(BlockStateProperties.LIT, true) : state;
						BlockPos pos = at(i % 12 * 2, 12 - i / 12 * 5);
						put(level, pos, state);
						CompoundTag tag = new CompoundTag();
						tag.putString("name", i % 2 == 0 ? "empire" : "norska");
						tag.putInt("color", 0xAA2222);
						if (level.getBlockEntity(pos) != null && (state.getBlock() instanceof FlagBlock || name.startsWith("altar"))) {
							level.getBlockEntity(pos).loadWithComponents(tag, level.registryAccess());
							level.sendBlockUpdated(pos, state, state, 3);
						}
						i++;
					}
				});
			}
			case 45 -> ClientSmoke.shot(mc, "12_furniture");
			case 50 -> {
				look(mc, 4, 5, 39, at(4, 32));
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					int x = 0;
					for (Direction d : Direction.Plane.HORIZONTAL) {
						put(level, at(x, 30), AWStructureRegistries.WOODEN_COFFIN.get().defaultBlockState().setValue(DecorProperties.COFFIN_DIRECTION,
								DecorProperties.Coffin.valueOf(d.getName().toUpperCase(java.util.Locale.ROOT))));
						put(level, at(x - 14, 30), AWStructureRegistries.STONE_COFFIN.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d));
						x += 5;
					}
					put(level, at(3, 34), AWStructureRegistries.WOODEN_COFFIN.get().defaultBlockState().setValue(DecorProperties.UPRIGHT, true).setValue(DecorProperties.WOOD, DecorProperties.Wood.SPRUCE)
							.setValue(DecorProperties.COFFIN_DIRECTION, DecorProperties.Coffin.SOUTH));
					put(level, at(6, 34), AWStructureRegistries.WOODEN_COFFIN.get().defaultBlockState().setValue(DecorProperties.UPRIGHT, true).setValue(DecorProperties.COFFIN_DIRECTION, DecorProperties.Coffin.SOUTH_WEST));
					put(level, at(0, 35), AWStructureRegistries.ADVANCED_LOOT_CHEST.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
					CompoundTag loot = new CompoundTag();
					loot.putBoolean("hasLoot", true);
					loot.putString("lootTableName", "ancientwarfare:chests/castle_treasury_high_value");
					loot.putInt("lootRolls", 3);
					((LootContainer) level.getBlockEntity(at(0, 35))).loot().set(loot);
				});
			}
			case 80 -> {
				ClientSmoke.shot(mc, "13_coffins");
				ClientSmoke.server(mc, p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
			}
			case 90 -> use(mc, at(3, 34));
			case 115 -> {
				ClientSmoke.shot(mc, "14_open_coffin");
				use(mc, at(0, 35));
			}
			case 130 -> {
				boolean open = mc.player.containerMenu instanceof ChestMenu;
				int items = 0;
				for (int i = 0; open && i < 27; i++) {
					items += mc.player.containerMenu.getSlot(i).getItem().isEmpty() ? 0 : 1;
				}
				ClientSmoke.check(items > 0, "loot chest opened with " + items + " stacks");
				ClientSmoke.shot(mc, "15_loot_chest");
				mc.player.closeContainer();
			}
			case 135 -> ClientSmoke.server(mc, p -> {
				List<ItemStack> stacks = new ArrayList<>();
				AWStructureRegistries.TAB.get().getDisplayItems().forEach(stacks::add);
				p.getInventory().clearContent();
				for (int i = 0; i < 36 && i < stacks.size(); i++) {
					p.getInventory().items.set(i, stacks.get(i * stacks.size() / 36));
				}
				p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			});
			case 145 -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
			case 160 -> ClientSmoke.shot(mc, "16_items");
			case 165 -> {
				return true;
			}
			default -> {}
		}
		return false;
	}
}
