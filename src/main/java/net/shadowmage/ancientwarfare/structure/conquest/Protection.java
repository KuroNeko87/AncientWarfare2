package net.shadowmage.ancientwarfare.structure.conquest;

import net.shadowmage.ancientwarfare.core.api.Glance;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlock;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/** What a building does for its owners before it is taken: guards watch the chests, and walls are slow to dig through. */
@EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID)
public final class Protection {
	/** Clients need to know the buildings this near, or blocks would seem to break and come back. */
	private static final int NEAR = 96;

	/** A building as a client knows it. {@code guarded}: its walls hold against this player. */
	public record Zone(BoundingBox box, boolean guarded, Set<BlockPos> containers) {
		public void write(FriendlyByteBuf buf) {
			for (int v : new int[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()}) {
				buf.writeVarInt(v);
			}
			buf.writeBoolean(guarded);
			buf.writeCollection(containers, BlockPos.STREAM_CODEC);
		}

		public static Zone read(FriendlyByteBuf buf) {
			BoundingBox box = new BoundingBox(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
			return new Zone(box, buf.readBoolean(), buf.readCollection(HashSet::new, BlockPos.STREAM_CODEC));
		}
	}

	private static final WeakHashMap<ServerPlayer, List<Zone>> SENT = new WeakHashMap<>();
	/** On the client: what is near the player. */
	private static volatile List<Zone> known = List.of();

	private Protection() {}

	public static void show(List<Zone> zones) {
		known = zones;
	}

	private static boolean free(Player player) {
		return player.isCreative() || player.isSpectator();
	}

	// ---- chests

	/** Why this player may not open the container, or null. */
	@Nullable
	public static Component refusal(ServerLevel level, BlockPos pos, Player player) {
		StructureRecords.Entry building = !AWStructureConfig.CHEST_PROTECTION.get() || free(player) ? null : StructureRecords.of(level).at(pos);
		if (building == null || !holdsLoot(level, building, pos)) {
			return null;
		}
		boolean stealing = AWStructureConfig.ALLOW_STEALING.get();
		if (!stealing && building.keepsOut(level, player)) {
			return Component.translatable("message.ancientwarfarestructure.chest_not_yours");
		}
		for (Mob mob : level.getEntitiesOfClass(Mob.class, AABB.of(building.box), Mob::isAlive)) {
			if (stealing ? sees(mob, player) : fights(mob)) {
				int glow = AWStructureConfig.HIGHLIGHT.get();
				if (glow > 0) {
					mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, glow));
				}
				return Component.translatable("message.ancientwarfarestructure." + (stealing ? "chest_seen" : "chest_defended"), mob.getDisplayName());
			}
		}
		return null;
	}

	/** Whose a container of a building is, as long as nobody has claimed the building. */
	public static void glance(ServerLevel level, BlockPos pos, Player player, Consumer<Component> say) {
		StructureRecords.Entry building = !AWStructureConfig.CHEST_PROTECTION.get() ? null : StructureRecords.of(level).at(pos);
		if (building != null && !building.faction.isEmpty() && building.keepsOut(level, player) && holdsLoot(level, building, pos)) {
			say.accept(building.claimed() ? Glance.line("owner", building.ownerName()) : Glance.line("faction_owner", Component.translatable("faction.ancientwarfarenpc." + building.faction)));
		}
	}

	/** A container that came with the building. What players put there themselves is theirs. */
	static boolean holdsLoot(ServerLevel level, StructureRecords.Entry building, BlockPos pos) {
		BlockEntity be = level.getBlockEntity(pos);
		return be != null && (building.containers(level).contains(pos) || be instanceof LootContainer);
	}

	private static boolean fights(Mob mob) {
		return mob instanceof FactionNpc npc ? npc.role().way != NpcRole.Way.NONE : stationed(mob);
	}

	/** Creatures of other mods that stand in for the people of a building. */
	private static boolean stationed(Mob mob) {
		return !(mob instanceof FactionNpc) && EncounterMobs.mark(mob).getInt("resistance") > 0 && !EncounterMobs.mark(mob).getBoolean("peaceful");
	}

	/** As in 1.12.2 it does not matter what the faction thinks of the player. Traders and bards mind their own business. */
	private static boolean sees(Mob mob, Player player) {
		if (mob instanceof FactionNpc npc ? npc.role() == NpcRole.TRADER || npc.role() == NpcRole.BARD : !stationed(mob)) {
			return false;
		}
		if (mob instanceof FactionNpc npc && !npc.notices(player)) {
			return false;
		}
		double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE) * player.getVisibilityPercent(mob);
		return mob.distanceToSqr(player) <= range * range && mob.hasLineOfSight(player);
	}

	@SubscribeEvent
	public static void open(PlayerInteractEvent.RightClickBlock event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return; // the client may think the lid opened; no window comes
		}
		Component refusal = refusal(level, event.getPos(), event.getEntity());
		if (refusal != null) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.FAIL);
			event.getEntity().displayClientMessage(refusal, true);
		}
	}

	// ---- walls

	/** Walls and loot containers. Doors, torches and the like give way as usual, and so do spawners. */
	private static boolean sturdy(Level level, BlockPos pos, BlockState state, boolean container) {
		return container || state.isCollisionShapeFullBlock(level, pos) && !(state.getBlock() instanceof SpawnerBlock) && !(state.getBlock() instanceof AdvancedSpawnerBlock);
	}

	@SubscribeEvent
	public static void dig(PlayerEvent.BreakSpeed event) {
		Player player = event.getEntity();
		BlockPos pos = event.getPosition().orElse(null);
		if (pos == null || free(player) || !AWStructureConfig.BLOCK_PROTECTION.get()) {
			return;
		}
		boolean slow;
		if (player.level() instanceof ServerLevel level) {
			StructureRecords.Entry building = StructureRecords.of(level).at(pos);
			slow = building != null && building.keepsOut(level, player) && sturdy(level, pos, event.getState(), holdsLoot(level, building, pos));
		} else {
			Zone zone = null;
			for (Zone z : known) {
				if (z.box.isInside(pos) && (zone == null || StructureRecords.volume(z.box) < StructureRecords.volume(zone.box))) {
					zone = z;
				}
			}
			slow = zone != null && zone.guarded && sturdy(player.level(), pos, event.getState(), zone.containers.contains(pos) || player.level().getBlockEntity(pos) instanceof LootContainer);
		}
		if (slow) {
			event.setNewSpeed(event.getNewSpeed() / AWStructureConfig.BLOCK_PROTECTION_FACTOR.get().floatValue());
		}
	}

	/** Whatever is put here later belongs to whoever puts it. */
	@SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
	public static void broken(BlockEvent.BreakEvent event) {
		if (event.getLevel() instanceof ServerLevel level) {
			StructureRecords.of(level).forget(event.getPos());
		}
	}

	@SubscribeEvent
	public static void tell(PlayerTickEvent.Post event) {
		if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 5) {
			return;
		}
		ServerLevel level = player.serverLevel();
		List<Zone> zones = StructureRecords.of(level).around(player.blockPosition(), NEAR).stream()
				.map(e -> new Zone(e.box, e.keepsOut(level, player), Set.copyOf(e.containers(level)))).toList();
		if (!zones.equals(SENT.getOrDefault(player, List.of()))) {
			SENT.put(player, zones);
			AWStructureNetwork.zones(player, zones);
		}
	}

	@SubscribeEvent
	public static void changedWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
		if (event.getEntity() instanceof ServerPlayer player && SENT.remove(player) != null) {
			AWStructureNetwork.zones(player, List.of());
		}
	}
}
