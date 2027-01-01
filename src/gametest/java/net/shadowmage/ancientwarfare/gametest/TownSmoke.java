package net.shadowmage.ancientwarfare.gametest;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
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
				case 280 -> ClientSmoke.server(mc, p -> { // in survival the people of the town come
					p.setInvulnerable(true);
					p.setGameMode(GameType.SURVIVAL);
				});
				case 480 -> ClientSmoke.server(mc, p -> {
					var people = p.serverLevel().getEntitiesOfClass(FactionNpc.class, p.getBoundingBox().inflate(80.0D));
					double nearest = people.stream().mapToDouble(n -> n.distanceTo(p)).min().orElse(0.0D);
					AncientWarfareCore.LOG.info("AW SMOKE town: {} people, the nearest at {}, {} ms for a tick", people.size(), nearest, p.server.getAverageTickTimeNanos() / 1.0E6D);
					ClientSmoke.check(people.size() > 10, people.size() + " people are in the street");
				});
				case 485 -> ClientSmoke.shot(mc, "43_town_people");
				case 490 -> ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.CREATIVE);
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					ServerLevel level = p.serverLevel();
					int x = 0;
					for (EntityType<? extends Mob> type : List.of(EntityType.HORSE, EntityType.POLAR_BEAR, EntityType.PIG)) {
						Mob mount = type.create(level);
						FactionNpc rider = AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get().create(level);
						mount.moveTo(middle.getX() - 2.5D + 3 * x++, GROUND + 61, middle.getZ() + 0.5D, 90.0F, 0.0F);
						rider.moveTo(mount.position());
						rider.join("norska");
						mount.setYBodyRot(90.0F);
						mount.setNoAi(true);
						mount.setNoGravity(true);
						rider.setNoAi(true);
						level.addFreshEntity(mount);
						level.addFreshEntity(rider);
						rider.startRiding(mount, true);
					}
				});
				case 500 -> look(mc, 0, 61, -5, 0, 61.2, 0);
				case 560 -> ClientSmoke.shot(mc, "44_riders");
				case 565 -> {
					mc.options.hideGui = false;
					return true;
				}
				default -> {}
			}
		}
		return false;
	}
}
