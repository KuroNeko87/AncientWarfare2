package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateType;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;

import java.util.List;

/** Opens the settings of a spawner, a loot chest, a sound block and a gate by hand, changes something in each and looks what arrived. */
final class SettingsSmoke {
	private static BlockPos home;
	private static GateEntity gate;

	private SettingsSmoke() {}

	private static BlockPos at(int x) {
		return home.offset(x, 0, 2);
	}

	/** Buttons whose text begins like this, from the top. */
	private static List<Button> buttons(Minecraft mc, String text) {
		return mc.screen.children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().startsWith(text)).map(c -> (Button) c).toList();
	}

	private static void press(Minecraft mc, String text) {
		List<Button> found = buttons(mc, text);
		if (found.isEmpty()) {
			throw new IllegalStateException("no button " + text + " in " + mc.screen);
		}
		found.get(0).onPress();
	}

	private static void type(Minecraft mc, String before, String now) {
		((EditBox) mc.screen.children().stream().filter(c -> c instanceof EditBox b && b.getValue().equals(before)).findFirst().orElseThrow(() -> new IllegalStateException("no field with " + before))).setValue(now);
	}

	private static void use(Minecraft mc, BlockPos pos, boolean sneak) {
		ClientSmoke.server(mc, p -> {
			p.lookAt(EntityAnchorArgument.Anchor.EYES, pos.getCenter());
			p.setShiftKeyDown(sneak);
			p.level().getBlockState(pos).use(p.level(), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
			p.setShiftKeyDown(false);
		});
	}

	private static void opened(Minecraft mc, String title) {
		Screen screen = mc.screen;
		ClientSmoke.check(screen != null && screen.getTitle().getString().equals(title), "settings open: " + title + (screen == null ? ", but nothing is" : ", shown: " + screen.getTitle().getString()));
	}

	/** @return true when finished */
	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				mc.setScreen(null);
				ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.CREATIVE);
					p.getInventory().clearContent();
					home = p.blockPosition().offset(-40, 0, 0).atY(-60);
					ServerLevel level = p.serverLevel();
					for (BlockPos q : BlockPos.betweenClosed(home.offset(-6, 0, -2), home.offset(6, 5, 8))) {
						level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
					}
					p.teleportTo(level, home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 0, 0);
					level.setBlockAndUpdate(at(-3), AWStructureRegistries.ADVANCED_SPAWNER.get().defaultBlockState());
					level.setBlockAndUpdate(at(-1), AWStructureRegistries.ADVANCED_LOOT_CHEST.get().defaultBlockState());
					level.setBlockAndUpdate(at(1), AWStructureRegistries.SOUND_BLOCK.get().defaultBlockState());
					gate = GateEntity.create(level, GateType.VERTICAL_WOODEN, home.offset(-1, 0, 5), home.offset(1, 2, 5), Direction.SOUTH);
					level.addFreshEntity(gate);
				});
			}
			case 25 -> use(mc, at(-3), false);
			case 35 -> {
				opened(mc, "Advanced spawner");
				press(mc, "Add a group");
				press(mc, "Add a creature");
				press(mc, "Add a creature");
				type(mc, "16", "24");
			}
			case 38 -> ClientSmoke.shot(mc, "50_spawner");
			case 40 -> {
				for (int i = 0; i < 30; i++) {
					mc.screen.mouseScrolled(mc.screen.width / 2.0D, 60, -1);
				}
			}
			case 43 -> {
				ClientSmoke.shot(mc, "51_spawner_creatures");
				press(mc, "minecraft:zombie");
			}
			case 46 -> {
				ClientSmoke.shot(mc, "52_choose_creature");
				((EditBox) mc.screen.children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow()).setValue("minecraft:husk");
				press(mc, "Use what I typed");
			}
			case 50 -> press(mc, "Done");
			case 60 -> ClientSmoke.server(mc, p -> {
				var s = ((AdvancedSpawnerBlockEntity) p.level().getBlockEntity(at(-3))).legacySettings();
				ClientSmoke.check(s.getInt("playerRange") == 24 && s.toString().contains("minecraft:husk") && s.toString().contains("minecraft:zombie"), "spawner settings arrived: " + s);
				p.level().setBlockAndUpdate(at(-3), Blocks.AIR.defaultBlockState());
			});
			case 65 -> use(mc, at(-1), true);
			case 75 -> {
				opened(mc, "Loot");
				press(mc, "Loot: none");
				press(mc, "Splash potion");
				press(mc, "Add an effect");
				press(mc, "Creature on opening");
				press(mc, "Message on opening");
				press(mc, "Choose...");
			}
			case 80 -> {
				EditBox search = (EditBox) mc.screen.children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow();
				search.setValue("treasury");
			}
			case 83 -> {
				ClientSmoke.shot(mc, "53_choose_loot");
				mc.screen.mouseClicked(mc.screen.width / 2.0D, 57, 0); // the first in the list
			}
			case 86 -> ClientSmoke.shot(mc, "54_loot");
			case 88 -> press(mc, "Done");
			case 98 -> ClientSmoke.server(mc, p -> {
				var loot = ((LootContainer) p.level().getBlockEntity(at(-1))).loot().tag();
				ClientSmoke.check(loot.getBoolean("hasLoot") && loot.getString("lootTableName").contains("treasury") && loot.getBoolean("splashPotion"), "loot settings arrived: " + loot);
			});
			case 103 -> use(mc, at(1), false);
			case 113 -> {
				opened(mc, "Sound block");
				press(mc, "Add a sound");
				press(mc, "Choose...");
				((EditBox) mc.screen.children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow()).setValue("minecraft:block.bell.use");
				press(mc, "Use what I typed");
			}
			case 116 -> ClientSmoke.shot(mc, "55_sound");
			case 118 -> press(mc, "Done");
			case 128 -> {
				ClientSmoke.server(mc, p -> ClientSmoke.check(((SoundBlockEntity) p.level().getBlockEntity(at(1))).tunes().getList("entries", Tag.TAG_COMPOUND).size() == 1, "sound settings arrived"));
				ClientSmoke.check(((SoundBlockEntity) mc.level.getBlockEntity(at(1))).entries().size() == 1, "the client knows the sound");
			}
			case 133 -> use(mc, home.offset(0, 1, 5), true);
			case 143 -> {
				opened(mc, "Gate");
				press(mc, "No faction");
				mc.screen.mouseClicked(mc.screen.width / 2.0D, 57, 0);
			}
			case 146 -> ClientSmoke.shot(mc, "56_gate");
			case 148 -> press(mc, "Done");
			case 158 -> {
				ClientSmoke.server(mc, p -> {
					ClientSmoke.check(!gate.faction().isEmpty(), "gate settings arrived: " + gate.faction());
					p.level().setBlockAndUpdate(at(3), AWStructureRegistries.BUILDING_MARKER.get().defaultBlockState());
				});
			}
			case 163 -> use(mc, home.offset(0, 1, 5), true);
			case 173 -> press(mc, "Take it down");
			case 183 -> {
				ClientSmoke.server(mc, p -> ClientSmoke.check(gate.isRemoved(), "the gate is taken down"));
				BlockPos marker = at(3);
				mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(marker), Direction.NORTH, marker, false));
			}
			case 186 -> {
				press(mc, "Loot for");
				press(mc, "Creature or NPC");
			}
			case 189 -> {
				ClientSmoke.check(!buttons(mc, "Guards").isEmpty(), "marker kinds go round");
				ClientSmoke.shot(mc, "57_marker");
			}
			case 191 -> mc.setScreen(null);
			case 195 -> {
				return true;
			}
			default -> {}
		}
		return false;
	}
}
