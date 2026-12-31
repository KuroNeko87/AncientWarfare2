package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;

import java.nio.file.Files;
import java.nio.file.Path;

/** Records, exports, previews, places and undoes a building the way a player would, through the real tools and screens. */
final class BuildingSmoke {
	private static BlockPos home;

	private BuildingSmoke() {}

	static void reset() {
		home = null;
	}

	private static BlockPos ground(int x, int y, int z) {
		return home.offset(x, y - 1, z);
	}

	private static void hold(Minecraft mc, Item item) {
		ClientSmoke.server(mc, p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)));
	}

	private static void click(Minecraft mc, BlockPos pos, Direction face) {
		mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
	}

	private static void use(Minecraft mc) {
		mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
	}

	private static void look(Minecraft mc, double dx, double dz, BlockPos at) {
		ClientSmoke.server(mc, p -> {
			p.teleportTo(p.serverLevel(), home.getX() + dx, home.getY() + 3, home.getZ() + dz, 0, 0);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(at));
		});
	}

	private static Button button(Minecraft mc, String key) {
		String text = net.minecraft.network.chat.Component.translatable("gui.ancientwarfarestructure." + key).getString();
		for (GuiEventListener child : mc.screen.children()) {
			if (child instanceof Button b && b.getMessage().getString().equals(text)) {
				return b;
			}
		}
		throw new IllegalStateException("no button " + text);
	}

	private static String messages() {
		StringBuilder out = new StringBuilder();
		StructureClient.messages().forEach(m -> out.append(m.getString()).append(" | "));
		return out.toString();
	}

	/** @return true when finished */
	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				home = mc.player.blockPosition().offset(12, 0, 0);
				ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.CREATIVE);
					p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(60.0D); // clicks everything from one place
					ServerLevel level = p.serverLevel();
					for (BlockPos pos : BlockPos.betweenClosed(ground(0, 1, 0), ground(6, 4, 6))) {
						boolean wall = pos.getX() == home.getX() || pos.getX() == home.getX() + 6 || pos.getZ() == home.getZ() || pos.getZ() == home.getZ() + 6;
						boolean corner = (pos.getX() == home.getX() || pos.getX() == home.getX() + 6) && (pos.getZ() == home.getZ() || pos.getZ() == home.getZ() + 6);
						level.setBlockAndUpdate(pos, (corner ? Blocks.OAK_LOG : wall ? Blocks.BRICKS : Blocks.AIR).defaultBlockState());
					}
					for (int x = 0; x < 7; x++) {
						for (int z = 0; z < 7; z++) {
							level.setBlockAndUpdate(ground(x, 5, z), (z == 0 || z == 6 ? Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, z == 0 ? Direction.SOUTH : Direction.NORTH)
									: Blocks.SPRUCE_PLANKS.defaultBlockState()));
						}
					}
					level.setBlockAndUpdate(ground(3, 1, 6), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH));
					level.setBlockAndUpdate(ground(3, 2, 6), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
					level.setBlockAndUpdate(ground(1, 3, 6), Blocks.GLASS.defaultBlockState());
					level.setBlockAndUpdate(ground(5, 3, 6), Blocks.GLASS.defaultBlockState());
				});
				hold(mc, AWStructureRegistries.STRUCTURE_SCANNER.get());
				look(mc, 3.5, 14, ground(3, 2, 3));
			}
			case 30 -> click(mc, ground(0, 1, 0), Direction.UP);
			case 35 -> click(mc, ground(6, 5, 6), Direction.UP);
			case 40 -> click(mc, ground(3, 0, 7), Direction.UP);
			case 50 -> {
				ItemStack held = mc.player.getMainHandItem();
				ClientSmoke.check(StructureScannerItem.step(held) == 3 && StructureScannerItem.facing(held) == Direction.SOUTH, "scanner holds two corners and an entrance facing out");
				ClientSmoke.shot(mc, "5_selection");
				use(mc);
			}
			case 60 -> {
				ClientSmoke.check(mc.screen != null, "scanner screen opened");
				EditBox id = (EditBox) mc.screen.children().get(0);
				id.setValue("awsmoke:cottage");
				((EditBox) mc.screen.children().get(1)).setValue("Brick Cottage");
			}
			case 61 -> button(mc, "scanner.worldgen").onPress();
			case 62 -> {
				ClientSmoke.check(mc.screen != null && mc.screen.getTitle().getString().contains("by themselves"), "window for new land opened");
				((net.minecraft.client.gui.components.Button) mc.screen.children().get(0)).onPress(); // comes by itself
			}
			case 64 -> {
				ClientSmoke.check(mc.screen.children().size() > 20, "the form has " + mc.screen.children().size() + " parts");
				mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith("No monsters")).forEach(c -> ((net.minecraft.client.gui.components.Button) c).onPress());
				mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith("In every biome")).toList().forEach(c -> ((net.minecraft.client.gui.components.Button) c).onPress());
			}
			case 65 -> ClientSmoke.shot(mc, "5b_worldgen");
			case 66 -> {
				mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().equals(net.minecraft.network.chat.CommonComponents.GUI_DONE)).toList().forEach(c -> ((net.minecraft.client.gui.components.Button) c).onPress());
				ClientSmoke.check(((EditBox) mc.screen.children().get(0)).getValue().equals("awsmoke:cottage"), "back at the scanner with its name");

			}
			case 69 -> ClientSmoke.shot(mc, "5c_scanner");
			case 70 -> button(mc, "scanner.validate").onPress();
			case 75 -> {
				ClientSmoke.check(!messages().isEmpty(), "server checked the building: " + messages());
				button(mc, "scanner.export").onPress();
			}
			case 90 -> {
				Path pack = BuildingExporter.root().resolve("awsmoke");
				boolean done = Files.exists(pack.resolve("data/awsmoke/structure/cottage.nbt")) && Files.exists(pack.resolve("data/awsmoke/aw_buildings/cottage.json"));
				ClientSmoke.check(done || messages().contains("exists"), "exported from the screen: " + messages());
				try {
					String file = done ? Files.readString(pack.resolve("data/awsmoke/aw_buildings/cottage.json")) : "";
					ClientSmoke.check(messages().contains("exists") || file.contains("prevent_hostile_spawns") && file.contains("excluded_biomes"), "where it comes by itself is in the file");
				}
				catch (java.io.IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
				ClientSmoke.shot(mc, "6_export");
				mc.setScreen(null);
				ClientSmoke.server(mc, p -> { // put the pack into the world, as a player would copy the folder
					try {
						Path to = p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("awsmoke");
						org.apache.commons.io.FileUtils.copyDirectory(pack.toFile(), to.toFile());
						p.server.getPackRepository().reload();
						java.util.List<String> all = new java.util.ArrayList<>(p.server.getPackRepository().getSelectedIds());
						all.add("file/awsmoke");
						p.server.reloadResources(all);
					}
					catch (java.io.IOException e) {
						throw new java.io.UncheckedIOException(e);
					}
				});
				hold(mc, AWStructureRegistries.STRUCTURE_BUILDER.get());
			}
			case 150 -> use(mc);
			case 170 -> {
				ClientSmoke.check(StructureClient.buildings().size() > 1000 && StructureClient.buildings().subList(0, 12).stream().anyMatch(b -> b.toString().equals("awsmoke:cottage")),
						"the exported pack is among the first in a list of " + StructureClient.buildings().size());
				((EditBox) mc.screen.children().get(0)).setValue("cottage");
			}
			case 175 -> {
				AbstractWidget search = (AbstractWidget) mc.screen.children().get(0);
				mc.screen.mouseClicked(search.getX() + 20, 60, 0);
			}
			case 185 -> {
				ClientSmoke.shot(mc, "7_builder");
				mc.setScreen(null);
				click(mc, ground(-8, 0, 7), Direction.UP);
			}
			case 195 -> look(mc, -2, 17, ground(-4, 2, 3)); // not in the same tick: the server ignores clicks during a teleport
			case 215 -> {
				ClientSmoke.check(StructureBuilderItem.selected(mc.player.getMainHandItem()) != null, "structure chosen from the list");
				ClientSmoke.shot(mc, "8_preview");
				ClientSmoke.check(mc.level.getBlockState(ground(-8, 1, 6)).isAir(), "a preview changes nothing");
				use(mc);
			}
			case 225 -> button(mc, "builder.place").onPress();
			case 245 -> {
				ClientSmoke.check(mc.level.getBlockState(ground(-8, 1, 6)).is(Blocks.OAK_DOOR), "placed with its door at the entrance: " + mc.level.getBlockState(ground(-8, 1, 6)));
				ClientSmoke.shot(mc, "9_builder_placed");
				mc.setScreen(null);
			}
			case 250 -> ClientSmoke.shot(mc, "10_placed");
			case 252 -> use(mc);
			case 256 -> button(mc, "builder.undo").onPress();
			case 270 -> {
				ClientSmoke.check(mc.level.getBlockState(ground(-8, 1, 6)).isAir() && mc.level.getBlockState(ground(-11, 1, 0)).isAir(), "undo took it back: " + messages());
				mc.setScreen(null);
				hold(mc, AWStructureRegistries.BUILDING_MARKER_ITEM.get());
			}
			case 285 -> click(mc, ground(-4, 0, 9), Direction.UP);
			case 295 -> click(mc, ground(-4, 1, 9), Direction.UP);
			case 305 -> {
				ClientSmoke.check(mc.screen != null, "marker screen opened");
				ClientSmoke.shot(mc, "11_marker");
			}
			case 310 -> {
				return true;
			}
			default -> {}
		}
		return false;
	}
}
