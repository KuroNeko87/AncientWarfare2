package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.town.TownTypes;
import net.shadowmage.ancientwarfare.structure.town.Towns;

/** A walled town is built, and pictures are taken from above, before the gate and in the street. */
class TownSmoke {
	private static final int SIZE = 12;
	/** What it stands on: the ground of a flat world. */
	private static final int GROUND = -61;
	private static BlockPos middle;
	private static volatile boolean stands;
	private static int stoodAt;

	private static void look(Minecraft mc, double x, double y, double z, double tx, double ty, double tz) {
		ClientSmoke.server(mc, p -> {
			p.teleportTo(p.serverLevel(), middle.getX() + x, GROUND + 1 + y, middle.getZ() + z, 0, 0);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			p.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(middle.getX() + tx, GROUND + 1 + ty, middle.getZ() + tz));
		});
	}

	static boolean step(Minecraft mc, int t) {
		if (t == 5) {
			middle = new BlockPos((mc.player.blockPosition().getX() >> 4) * 16 + 4000, GROUND, (mc.player.blockPosition().getZ() >> 4) * 16);
			ClientSmoke.server(mc, p -> {
				ServerLevel level = p.serverLevel();
				mc.execute(() -> mc.setScreen(null));
				p.setGameMode(GameType.CREATIVE);
				p.getInventory().clearContent();
				level.setDayTime(5000);
				p.teleportTo(level, middle.getX(), GROUND + 90, middle.getZ(), 0, 60);
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
				level.getChunkAt(middle);
				ClientSmoke.check(Towns.of(level).force(level, TownTypes.all().get(AncientWarfareCore.id("norska_walled_town")), middle, SIZE), "a town begins");
			});
			mc.options.hideGui = true;
			mc.options.renderDistance().set(12);
		} else if (t > 40 && stoodAt == 0) {
			if (t % 20 == 0) {
				ClientSmoke.server(mc, p -> stands = !Towns.of(p.serverLevel()).building());
			}
			if (stands || t > 4000) {
				ClientSmoke.check(stands, "the town stands after " + t + " ticks");
				stoodAt = t;
			}
		} else if (stoodAt > 0) {
			switch (t - stoodAt) {
				case 5 -> look(mc, -75, 65, -75, 0, 0, 0);
				case 125 -> ClientSmoke.shot(mc, "40_town_from_above");
				case 130 -> look(mc, -0.5, 6, -88, -0.5, 5, 0); // on the road before the northern gate
				case 200 -> ClientSmoke.shot(mc, "41_town_gate");
				case 205 -> look(mc, -0.5, 2, -40, -0.5, 4, 0);
				case 275 -> ClientSmoke.shot(mc, "42_town_street");
				case 280 -> {
					mc.options.hideGui = false;
					return true;
				}
				default -> {}
			}
		}
		return false;
	}
}
