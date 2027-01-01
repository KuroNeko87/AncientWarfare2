package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** What Jade shows about machines and people. */
final class JadeSmoke {
	private static Mob person;
	private static volatile String shown = "";

	/** Found by Jade like that of the mod itself. */
	@WailaPlugin
	public static class Listener implements IWailaPlugin {
		@Override
		public void registerClient(IWailaClientRegistration registration) {
			registration.addTooltipCollectedCallback((box, at) -> shown = box.getTooltip().getMessage());
		}
	}

	private JadeSmoke() {}

	private static BlockPos block(ServerPlayer p) {
		return p.blockPosition().offset(2, 0, 0);
	}

	private static void says(String what, String... words) {
		boolean all = true;
		for (String word : words) {
			all &= shown.contains(word);
		}
		ClientSmoke.check(all, what + ": " + shown.replace('\n', '|'));
	}

	private static void stand(ServerPlayer p, Mob who) {
		if (person != null) {
			person.discard();
		}
		person = who;
		who.setNoAi(true);
		who.moveTo(p.getX(), p.getY(), p.getZ() + 2.0D, 180.0F, 0.0F);
		p.serverLevel().addFreshEntity(who);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, who.getEyePosition());
	}

	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> ClientSmoke.server(mc, p -> {
				ServerLevel level = p.serverLevel();
				level.setBlockAndUpdate(block(p), Storages.AUTO_CRAFTING.get().defaultBlockState());
				WorkSiteBlockEntity site = (WorkSiteBlockEntity) level.getBlockEntity(block(p));
				site.begin(Owner.of(p), Direction.SOUTH);
				site.addEnergyFromWorker(1.0D);
				p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(block(p)));
			});
			case 45 -> {
				says("a machine", "Belongs to ", "Energy: 50 of 150");
				ClientSmoke.shot(mc, "70_machine");
			}
			case 50 -> ClientSmoke.server(mc, p -> {
				HiredNpc npc = AncientWarfareNpc.HIRED.get(HiredKind.WORKER).get().create(p.serverLevel());
				npc.setOwner(Owner.of(p));
				npc.setFood(2500);
				stand(p, npc);
			});
			case 90 -> {
				says("a worker", "Belongs to ", "Level 0", "Food for 2 minutes");
				ClientSmoke.shot(mc, "71_worker");
			}
			case 95 -> ClientSmoke.server(mc, p -> {
				FactionNpc npc = AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get().create(p.serverLevel());
				npc.join("pirate");
				stand(p, npc);
			});
			case 135 -> {
				says("a pirate", "Pirate: hostile to you");
				ClientSmoke.shot(mc, "72_pirate");
			}
			case 145 -> {
				return true;
			}
			default -> {}
		}
		return false;
	}
}
