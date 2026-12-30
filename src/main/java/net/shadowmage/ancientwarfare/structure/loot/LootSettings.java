package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What a chest, urn, coffin or gravestone does when it is opened. The stored form is that of 1.12.2 ("lootSettings"), so old data works as it
 * is; "plan", "refill" and "looted" are new. Everything here happens once: on the first opening, or once per player.
 */
public final class LootSettings {
	private static final Set<ResourceLocation> MISSING = new HashSet<>();

	/** The recorded settings. Used-up parts are switched off in here. */
	private CompoundTag tag = new CompoundTag();

	public void read(CompoundTag in) {
		tag = in.getCompound("lootSettings").copy();
	}

	public void write(CompoundTag out) {
		if (!tag.isEmpty()) {
			out.put("lootSettings", tag.copy());
		}
	}

	public CompoundTag tag() {
		return tag;
	}

	public void set(CompoundTag settings) {
		tag = settings;
	}

	public void clear() {
		tag = new CompoundTag();
	}

	@Nullable
	public ResourceLocation plan() {
		return tag.contains("plan") ? ResourceLocation.tryParse(tag.getString("plan")) : null;
	}

	@Nullable
	public ResourceLocation table() {
		ResourceLocation id = tag.getBoolean("hasLoot") ? ResourceLocation.tryParse(tag.getString("lootTableName")) : null;
		return id == null || id.getPath().isEmpty() ? null : id;
	}

	public int rolls() {
		return Mth.clamp(tag.getInt("lootRolls"), 1, 64);
	}

	public boolean hasLoot() {
		return plan() != null || table() != null;
	}

	/** Only a table rolled once: nothing a vanilla chest could not do. */
	public boolean plain() {
		return table() != null && plan() == null && rolls() == 1 && !tag.getBoolean("splashPotion") && !tag.getBoolean("spawnEntity") && !tag.getBoolean("hasMessage");
	}

	/** Traps come before treasure. @return false if one went off, and the container stays shut this time */
	public boolean trap(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player) {
		boolean open = true;
		LootPlan plan = plan() == null ? null : LootPlans.get(plan());
		if (!AWStructureConfig.LOOT_TRAPS.get()) {
			return true;
		}
		BlockPos beside = beside(pos, player);
		if (tag.getBoolean("splashPotion")) {
			tag.putBoolean("splashPotion", false);
			open = !potion(level, beside, player, tag.getList("effects", Tag.TAG_COMPOUND));
		}
		if (tag.getBoolean("spawnEntity")) {
			ResourceLocation id = ResourceLocation.tryParse(tag.getString("entity"));
			Boolean spawned = id == null ? Boolean.FALSE : EncounterMobs.trap(level, id, tag.getCompound("entityNBT"), beside);
			if (spawned != null) { // null: not available in this version yet, so the trap stays set
				tag.putBoolean("spawnEntity", false);
				open &= !spawned;
			}
		}
		if (plan != null && !tag.getBoolean("trapSprung")) {
			tag.putBoolean("trapSprung", true);
			if (plan.trap() != null) {
				Boolean spawned = EncounterMobs.trap(level, plan.trap(), new CompoundTag(), beside);
				open &= spawned == null || !spawned;
			}
		}
		return open;
	}

	private static BlockPos beside(BlockPos pos, @Nullable ServerPlayer player) {
		if (player == null) {
			return pos;
		}
		BlockPos to = player.blockPosition().subtract(pos);
		return pos.offset(Mth.clamp(to.getX(), -1, 1), Mth.clamp(to.getY(), 0, 1), Mth.clamp(to.getZ(), -1, 1));
	}

	private static boolean potion(ServerLevel level, BlockPos from, @Nullable ServerPlayer player, ListTag recorded) {
		List<MobEffectInstance> effects = new ArrayList<>();
		for (Tag t : recorded) {
			CompoundTag e = (CompoundTag) t;
			ResourceLocation id = ResourceLocation.tryParse(e.getString("RegistryName"));
			Replacements.Resolution r = id == null ? null : Replacements.resolve(ReplacementType.EFFECT, id, ReplacementContext.NONE);
			Holder<MobEffect> effect = r == null || r.empty() ? null : BuiltInRegistries.MOB_EFFECT.getHolder(r.id()).orElse(null);
			if (effect != null) {
				effects.add(new MobEffectInstance(effect, e.getInt("Duration"), Math.max(0, e.getByte("Amplifier")), e.getBoolean("Ambient"), !e.contains("ShowParticles") || e.getBoolean("ShowParticles")));
			}
		}
		if (effects.isEmpty()) {
			return false;
		}
		ThrownPotion thrown = new ThrownPotion(level, from.getX() + 0.5D, from.getY() + 0.5D, from.getZ() + 0.5D);
		ItemStack bottle = new ItemStack(Items.SPLASH_POTION);
		bottle.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(), effects));
		thrown.setItem(bottle);
		Vec3 aim = player == null ? new Vec3(0.0D, 1.0D, 0.0D) : player.getEyePosition().subtract(thrown.position());
		thrown.shoot(aim.x, aim.y, aim.z, 0.5F, 1.0F);
		level.addFreshEntity(thrown);
		return true;
	}

	public void message(@Nullable ServerPlayer player) {
		if (player == null) {
			return;
		}
		LootPlan plan = plan() == null ? null : LootPlans.get(plan());
		if (tag.getBoolean("hasMessage")) {
			tag.putBoolean("hasMessage", false);
			player.sendSystemMessage(Component.translatable(tag.getString("playerMessage")));
		}
		if (plan != null && !plan.message().isEmpty() && !tag.getBoolean("messageShown")) {
			tag.putBoolean("messageShown", true);
			player.sendSystemMessage(Component.translatable(plan.message()));
		}
	}

	public boolean perPlayer() {
		LootPlan plan = plan() == null ? null : LootPlans.get(plan());
		if (plan != null && plan.perPlayer() != null) {
			return plan.perPlayer();
		}
		return switch (AWStructureConfig.LOOT_PER_PLAYER.get()) {
			case ALWAYS -> true;
			case NEVER -> false;
			case AUTO -> Integration.LOOTR.active();
		};
	}

	/** Whether this player finds something new. */
	public boolean fresh(ServerLevel level, @Nullable UUID player) {
		if (!hasLoot()) {
			return false;
		}
		CompoundTag looted = tag.getCompound("looted");
		String key = key(player);
		if (!looted.contains(key)) {
			return true;
		}
		LootPlan plan = plan() == null ? null : LootPlans.get(plan());
		return plan != null && plan.refill() > 0 && level.getGameTime() - looted.getLong(key) >= plan.refill();
	}

	private static String key(@Nullable UUID player) {
		return player == null ? "all" : player.toString();
	}

	/**
	 * Rolls the loot and remembers that it is taken. {@code who} is null when everyone shares it.
	 * Goes through ordinary loot tables with the player and place known, so loot modifiers of other mods apply.
	 */
	public List<ItemStack> take(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player, @Nullable UUID who) {
		List<ItemStack> out = new ArrayList<>();
		if (!fresh(level, who)) {
			return out;
		}
		CompoundTag looted = tag.getCompound("looted");
		looted.putLong(key(who), level.getGameTime());
		tag.put("looted", looted);
		if (plan() != null) {
			LootPlan plan = LootPlans.get(plan());
			if (plan == null) {
				once(plan(), "loot plan");
			} else {
				plan.pick(level, pos, player).forEach(t -> roll(level, pos, player, t.table(), t.rolls().roll(level.random), out));
			}
		} else {
			roll(level, pos, player, table(), rolls(), out);
			if (who == null) { // as before: spent for everyone
				tag.putBoolean("hasLoot", false);
				tag.remove("looted");
			}
		}
		return out;
	}

	private static void roll(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player, ResourceLocation id, int rolls, List<ItemStack> out) {
		Replacements.Resolution r = Replacements.resolve(ReplacementType.LOOT_TABLE, id, Map.of(), ReplacementContext.of(level, pos, null, "", "", 0), pos);
		if (r.empty()) {
			once(id, "loot table");
			return;
		}
		LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, r.id()));
		LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, pos.getCenter());
		if (player != null) {
			params.withLuck(player.getLuck()).withParameter(LootContextParams.THIS_ENTITY, player);
		}
		for (int i = 0; i < rolls; i++) {
			out.addAll(table.getRandomItems(params.create(LootContextParamSets.CHEST)));
		}
	}

	private static void once(ResourceLocation id, String what) {
		if (MISSING.add(id)) {
			AncientWarfareCore.LOG.warn("A loot container wants the {} {}, which does not exist", what, id);
		}
	}

	/** Puts items into random free slots. @return what did not fit */
	public static List<ItemStack> fill(net.minecraft.world.Container into, List<ItemStack> items, RandomSource random) {
		it.unimi.dsi.fastutil.objects.ObjectArrayList<Integer> free = new it.unimi.dsi.fastutil.objects.ObjectArrayList<>();
		for (int i = 0; i < into.getContainerSize(); i++) {
			if (into.getItem(i).isEmpty()) {
				free.add(i);
			}
		}
		net.minecraft.Util.shuffle(free, random);
		List<ItemStack> rest = new ArrayList<>();
		for (ItemStack stack : items) {
			for (int i = 0; i < into.getContainerSize() && !stack.isEmpty() && free.isEmpty(); i++) {
				ItemStack there = into.getItem(i);
				if (ItemStack.isSameItemSameComponents(there, stack)) {
					int moved = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
					there.grow(moved);
					stack.shrink(moved);
				}
			}
			if (stack.isEmpty()) {
				continue;
			}
			if (free.isEmpty()) {
				rest.add(stack);
			} else {
				into.setItem(free.remove(free.size() - 1), stack);
			}
		}
		return rest;
	}

	/** For operators looking at a container. */
	public Component describe() {
		return Component.literal(tag.isEmpty() ? "-" : NbtUtils.prettyPrint(tag));
	}
}
