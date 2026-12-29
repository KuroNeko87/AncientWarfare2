package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.combat.WeaponSwing;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;

import java.util.ArrayList;
import java.util.List;

/** Pictures of people with their weapons, at rest and in the middle of a blow. With -PwithBetterCombat they use its animations. */
class CombatSmoke {
	private static final String[][] ARMS = {{"ancientwarfarenpc:iron_spear", "ancientwarfarenpc:iron_shield"}, {"ancientwarfarenpc:iron_halberd", ""}, {"ancientwarfarenpc:golden_lance", "ancientwarfarenpc:gold_shield"},
			{"ancientwarfarenpc:iron_cleaver", "ancientwarfarenpc:iron_cleaver"}, {"ancientwarfarenpc:giant_club", ""}, {"ancientwarfarenpc:macuahuitl", ""}, {"ancientwarfarenpc:pitchfork", ""}, {"ancientwarfarenpc:scythe", ""},
			{"ancientwarfarenpc:sickle", ""}, {"minecraft:iron_sword", "ancientwarfarenpc:iron_shield"}, {"minecraft:bow", ""}, {"ancientwarfarenpc:iron_lance", ""}};
	private static final List<FactionNpc> PEOPLE = new ArrayList<>();
	private static BlockPos home;

	private static ItemStack item(String id) {
		return id.isEmpty() ? ItemStack.EMPTY : new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)));
	}

	private static void people(ServerLevel level) {
		for (int i = 0; i < ARMS.length; i++) {
			FactionNpc npc = AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get().create(level);
			double x = home.getX() + (i % 6) * 2.2D;
			double y = home.getY() + (i / 6) * 3.0D;
			npc.setCustomEquipment();
			npc.join(i % 2 == 0 ? "empire" : "norska");
			npc.setItemSlot(EquipmentSlot.MAINHAND, item(ARMS[i][0]));
			npc.setItemSlot(EquipmentSlot.OFFHAND, item(ARMS[i][1]));
			npc.setLeftHanded(i == 8);
			npc.setNoAi(true);
			npc.setNoGravity(true);
			npc.moveTo(x, y, home.getZ(), 30.0F, 0.0F);
			npc.setYBodyRot(30.0F);
			npc.setYHeadRot(30.0F);
			if (i == 9) {
				npc.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
				npc.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
			}
			level.addFreshEntity(npc);
			if (i == 11) {
				var horse = EntityType.HORSE.create(level);
				horse.setNoAi(true);
				horse.setNoGravity(true);
				horse.moveTo(x, y, home.getZ(), 30.0F, 0.0F);
				horse.setYBodyRot(30.0F);
				horse.setYHeadRot(30.0F);
				level.addFreshEntity(horse);
				npc.startRiding(horse, true);
			}
			PEOPLE.add(npc);
		}
	}

	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				home = mc.player.blockPosition().offset(900, 0, 0).atY(-60);
				ClientSmoke.server(mc, p -> {
					mc.execute(() -> mc.setScreen(null));
					p.setGameMode(GameType.CREATIVE);
					p.getInventory().clearContent();
					p.teleportTo(p.serverLevel(), home.getX() + 5.5D, home.getY() + 1.5D, home.getZ() + 8.5D, 0, 0);
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					p.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(home.getX() + 5.5D, home.getY() + 2.6D, home.getZ()));
					people(p.serverLevel());
				});
			}
			case 60 -> ClientSmoke.shot(mc, "30_weapons");
			case 65 -> blow(mc);
			case 69 -> ClientSmoke.shot(mc, "31_blow_raised");
			case 72 -> ClientSmoke.shot(mc, "32_blow_lands");
			case 78 -> ClientSmoke.shot(mc, "33_blow_after");
			case 120 -> blow(mc);
			case 126 -> ClientSmoke.shot(mc, "34_second_blow_lands");
			case 175 -> ClientSmoke.shot(mc, "35_weapons_again");
			default -> {
				return t > 180 && twins(mc, t - 180);
			}
		}
		return false;
	}

	/** A player, moved by Better Combat itself, and an NPC next to each other. They have to look the same. */
	private static final String[][] TWINS = {{"ancientwarfarenpc:giant_club", "two_handed_slam"}, {"minecraft:iron_axe", "two_handed_slam"}, {"ancientwarfarenpc:iron_halberd", "two_handed_slash_vertical_left"},
			{"ancientwarfarenpc:scythe", "two_handed_slash_horizontal_right"}, {"ancientwarfarenpc:iron_spear", "one_handed_stab"}};
	private static FactionNpc twin;

	private static boolean twins(Minecraft mc, int t) {
		if (!net.minecraftforge.fml.ModList.get().isLoaded("bettercombat") || t / 70 >= TWINS.length) {
			return true;
		}
		String[] what = TWINS[t / 70];
		switch (t % 70) {
			case 2 -> ClientSmoke.server(mc, p -> {
				if (twin == null) {
					p.teleportTo(p.serverLevel(), home.getX() + 60.5D, home.getY(), home.getZ() + 0.5D, 30.0F, 10.0F);
					p.getAbilities().flying = false;
					p.onUpdateAbilities();
					twin = AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get().create(p.serverLevel());
					twin.setCustomEquipment();
					twin.join("empire");
					twin.setNoAi(true);
					twin.moveTo(home.getX() + 58.5D, home.getY(), home.getZ() - 0.5D, 30.0F, 10.0F);
					twin.setYBodyRot(30.0F);
					twin.setYHeadRot(30.0F);
					p.serverLevel().addFreshEntity(twin);
				}
				p.setItemSlot(EquipmentSlot.MAINHAND, item(what[0]));
				twin.setItemSlot(EquipmentSlot.MAINHAND, item(what[0]));
			});
			case 30 -> {
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
				mc.options.hideGui = true;
			}
			case 40 -> {
				Player.play(mc, "bettercombat:" + what[1]);
				net.shadowmage.ancientwarfare.npc.client.NpcAnimator.swing(new WeaponSwing(twin.getId(), "bettercombat:" + what[1], false, 40, 10, 0.5F));
			}
			case 39, 45, 52, 60 -> ClientSmoke.shot(mc, "36_twin_" + t / 70 + "_" + t % 70);
			default -> {}
		}
		return false;
	}

	/** Not loaded without the mod. */
	private static class Player {
		private static void play(Minecraft mc, String animation) {
			((net.bettercombat.client.animation.PlayerAttackAnimatable) mc.player).playAttackAnimation(animation, net.bettercombat.logic.AnimatedHand.TWO_HANDED, 40.0F, 0.25F);
		}
	}

	private static void blow(Minecraft mc) {
		ClientSmoke.server(mc, p -> PEOPLE.forEach(npc -> npc.melee().begin(p)));
	}
}
