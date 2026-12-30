package net.shadowmage.ancientwarfare.structure.network;

import net.minecraft.core.registries.Registries;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;
import net.shadowmage.ancientwarfare.structure.block.StakeBlockEntity;
import net.shadowmage.ancientwarfare.structure.block.StatueBlockEntity;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.encounter.Encounters;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;
import net.shadowmage.ancientwarfare.structure.loot.LootPlans;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The settings of one block or gate, sent to an operator's screen and back again. What comes back is checked as if it were made up.
 *
 * @param first  what the server knows and the screen can offer: encounters, or loot tables
 * @param second factions, or loot plans
 */
public record BlockSettings(Kind kind, BlockPos pos, CompoundTag tag, List<String> first, List<String> second) implements CustomPacketPayload {
	public static final Type<BlockSettings> TYPE = new Type<>(AncientWarfareStructure.id("block_settings"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BlockSettings> CODEC = StreamCodec.ofMember(BlockSettings::write, BlockSettings::read);

	public enum Kind { SPAWNER, LOOT, SOUND, GATE, STAKE, STATUE }

	/** Clients may not send more than 32767 bytes at once. */
	public static final int MAX_BYTES = 30_000;
	/** Vanilla refuses packets above 1 MiB. */
	private static final int MAX_OFFER = 800_000;
	private static final int LISTS = 32;
	private static final Set<String> LOOT_KEYS = Set.of("hasLoot", "lootTableName", "lootRolls", "splashPotion", "effects", "spawnEntity", "entity", "entityNBT", "hasMessage", "playerMessage", "plan");

	public BlockSettings(Kind kind, BlockPos pos, CompoundTag tag) {
		this(kind, pos, tag, List.of(), List.of());
	}

	// ---- to the screen

	public static void open(ServerPlayer player, AdvancedSpawnerBlockEntity spawner) {
		CompoundTag tag = new CompoundTag();
		tag.putString("encounter", spawner.encounterId() == null ? "" : spawner.encounterId().toString());
		CompoundTag settings = spawner.legacySettings().copy();
		if (!settings.contains("spawnGroups")) { // a new one starts with what 1.12.2 gave it
			CompoundTag usual = new CompoundTag();
			Map.of("playerRange", 16, "maxNearbyMonsters", 8, "mobRange", 4, "spawnRange", 4, "spawnDelay", 400, "minDelay", 200, "maxDelay", 400).forEach(usual::putInt);
			settings = usual.merge(settings);
			settings.put("spawnGroups", new ListTag());
		}
		tag.put("settings", settings);
		send(player, new BlockSettings(Kind.SPAWNER, spawner.getBlockPos(), tag, ids(Encounters.all().keySet()), List.copyOf(Factions.all().keySet())));
	}

	public static void open(ServerPlayer player, BlockPos pos, LootContainer container) {
		CompoundTag tag = container.loot().tag().copy();
		List.of("looted", "trapSprung", "messageShown").forEach(tag::remove);
		send(player, new BlockSettings(Kind.LOOT, pos, tag, ids(player.server.reloadableRegistries().getKeys(Registries.LOOT_TABLE).stream().filter(id -> !id.getPath().startsWith("blocks/") && !AWStructureConfig.lists(AWStructureConfig.EXCLUDED_LOOT, id)).toList()),
				ids(LootPlans.all().keySet())));
	}

	public static void open(ServerPlayer player, SoundBlockEntity block) {
		CompoundTag tag = new CompoundTag();
		tag.put("tunes", block.tunes().copy());
		tag.putBoolean("disguised", block.disguise() != null);
		send(player, new BlockSettings(Kind.SOUND, block.getBlockPos(), tag));
	}

	public static void open(ServerPlayer player, GateEntity gate) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("gate", gate.getId());
		tag.putString("owner", gate.ownerName());
		tag.putString("faction", gate.faction());
		tag.putInt("health", gate.health());
		send(player, new BlockSettings(Kind.GATE, gate.blockPosition(), tag, List.of(), List.copyOf(Factions.all().keySet())));
	}

	public static void open(ServerPlayer player, StakeBlockEntity stake) {
		CompoundTag tag = new CompoundTag();
		tag.putString("creature", stake.creature() == null ? "" : stake.creature().toString());
		tag.putBoolean("onFire", stake.onFire());
		tag.putBoolean("burns", stake.getBlockState().getValue(DecorProperties.ON_FIRE));
		send(player, new BlockSettings(Kind.STAKE, stake.getBlockPos(), tag));
	}

	public static void open(ServerPlayer player, StatueBlockEntity statue) {
		send(player, new BlockSettings(Kind.STATUE, statue.getBlockPos(), statue.pose().copy()));
	}

	private static List<String> ids(Collection<ResourceLocation> ids) {
		List<String> out = new ArrayList<>();
		int size = 0;
		for (String id : ids.stream().map(ResourceLocation::toString).sorted().toList()) {
			if ((size += id.length() + 1) > MAX_OFFER) {
				break;
			}
			out.add(id);
		}
		return out;
	}

	private static void send(ServerPlayer player, BlockSettings settings) {
		AWStructureNetwork.send(player, settings);
	}

	// ---- packet

	@Override
	public Type<? extends CustomPacketPayload> type() {return TYPE;}

	void write(RegistryFriendlyByteBuf buf) {
		buf.writeEnum(kind);
		buf.writeBlockPos(pos);
		buf.writeNbt(tag);
		buf.writeCollection(first, FriendlyByteBuf::writeUtf);
		buf.writeCollection(second, FriendlyByteBuf::writeUtf);
	}

	static BlockSettings read(RegistryFriendlyByteBuf buf) {
		return new BlockSettings(buf.readEnum(Kind.class), buf.readBlockPos(), buf.readNbt(), buf.readList(FriendlyByteBuf::readUtf), buf.readList(FriendlyByteBuf::readUtf));
	}

	void handle(IPayloadContext context) {
		ServerPlayer player = (ServerPlayer) context.player();
		if (player == null) {
			StructureClient.openSettings(this);
		} else if (tag != null) {
			apply(player);
		}
	}

	// ---- and back

	/** @return whether anything was set */
	public boolean apply(ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		if (!player.canUseGameMasterBlocks() || !level.isLoaded(pos)) {
			return false;
		}
		if (kind == Kind.GATE) {
			return level.getEntity(tag.getInt("gate")) instanceof GateEntity gate && gate.getBoundingBox().distanceToSqr(player.position()) < 64.0D && gate(player, gate);
		}
		if (player.distanceToSqr(pos.getCenter()) >= 64.0D) {
			return false;
		}
		BlockEntity be = level.getBlockEntity(pos);
		if (kind == Kind.SPAWNER && be instanceof AdvancedSpawnerBlockEntity spawner) {
			return spawner(player, spawner);
		}
		if (kind == Kind.LOOT && be instanceof LootContainer container) {
			container.loot().set(loot(tag));
			be.setChanged();
			return true;
		}
		if (kind == Kind.SOUND && be instanceof SoundBlockEntity sound) {
			sound.configure(sounds(tag.getCompound("tunes")), tag.getBoolean("disguised"));
			return true;
		}
		if (kind == Kind.STAKE && be instanceof StakeBlockEntity stake) {
			stake.configure(valid(tag.getString("creature")) ? ResourceLocation.parse(tag.getString("creature")) : null, tag.getBoolean("onFire"));
			level.setBlockAndUpdate(pos, be.getBlockState().setValue(DecorProperties.ON_FIRE, tag.getBoolean("burns")));
			return true;
		}
		if (kind == Kind.STATUE && be instanceof StatueBlockEntity statue) {
			statue.configure(pose(tag));
			return true;
		}
		return false;
	}

	private boolean spawner(ServerPlayer player, AdvancedSpawnerBlockEntity spawner) {
		String name = tag.getString("encounter");
		if (name.isEmpty()) {
			spawner.configure(null, spawns(tag.getCompound("settings")));
			return true;
		}
		ResourceLocation id = ResourceLocation.tryParse(name);
		if (id == null || Encounters.get(id) == null) {
			say(player, "settings.no_encounter", name);
			return false;
		}
		CompoundTag settings = new CompoundTag();
		settings.putBoolean("transparent", tag.getCompound("settings").getBoolean("transparent"));
		spawner.configure(id, settings);
		return true;
	}

	/** Keys this version does not know stay as they were recorded. */
	private static CompoundTag spawns(CompoundTag in) {
		CompoundTag out = in.copy();
		List.of("playerRange", "mobRange").forEach(k -> number(out, k, 0, 256));
		List.of("minDelay", "maxDelay", "spawnDelay", "xpToDrop").forEach(k -> number(out, k, 0, 1_728_000));
		number(out, "maxNearbyMonsters", 0, 1000);
		number(out, "spawnRange", 0, 32);
		number(out, "spawnYOffset", -64, 64);
		ListTag groups = new ListTag();
		for (Tag g : in.getList("spawnGroups", Tag.TAG_COMPOUND)) {
			CompoundTag group = ((CompoundTag) g).copy();
			number(group, "groupWeight", 1, 1_000_000);
			ListTag creatures = new ListTag();
			for (Tag c : group.getList("settingsList", Tag.TAG_COMPOUND)) {
				CompoundTag creature = ((CompoundTag) c).copy();
				if (valid(creature.getString("entityId")) && creatures.size() < LISTS) {
					number(creature, "minToSpawn", 0, 64);
					number(creature, "maxToSpawn", creature.getInt("minToSpawn"), 64);
					number(creature, "remainingSpawnCount", -1, 1_000_000);
					creatures.add(creature);
				}
			}
			group.put("settingsList", creatures);
			if (groups.size() < LISTS) {
				groups.add(group);
			}
		}
		out.put("spawnGroups", groups);
		return out;
	}

	private static CompoundTag loot(CompoundTag in) {
		CompoundTag out = new CompoundTag();
		LOOT_KEYS.stream().filter(in::contains).forEach(k -> out.put(k, in.get(k).copy()));
		if (out.contains("plan") && !valid(out.getString("plan"))) {
			out.remove("plan");
		}
		number(out, "lootRolls", 1, 64);
		ListTag effects = new ListTag();
		for (Tag t : in.getList("effects", Tag.TAG_COMPOUND)) {
			CompoundTag effect = ((CompoundTag) t).copy();
			if (valid(effect.getString("RegistryName")) && effects.size() < LISTS) {
				number(effect, "Duration", 1, 1_728_000);
				effect.putByte("Amplifier", (byte) Mth.clamp(effect.getByte("Amplifier"), 0, 127));
				effects.add(effect);
			}
		}
		out.put("effects", effects);
		for (String[] pair : new String[][] {{"hasLoot", "lootTableName"}, {"spawnEntity", "entity"}}) {
			out.putBoolean(pair[0], out.getBoolean(pair[0]) && valid(out.getString(pair[1])));
		}
		out.putBoolean("splashPotion", out.getBoolean("splashPotion") && !effects.isEmpty());
		String message = out.getString("playerMessage");
		out.putString("playerMessage", message.substring(0, Math.min(1024, message.length())));
		out.putBoolean("hasMessage", out.getBoolean("hasMessage") && !message.isBlank());
		boolean nothing = !out.contains("plan") && List.of("hasLoot", "spawnEntity", "splashPotion", "hasMessage").stream().noneMatch(out::getBoolean);
		return nothing ? new CompoundTag() : out;
	}

	private static CompoundTag sounds(CompoundTag in) {
		CompoundTag out = in.copy();
		number(out, "playerRange", 0, 256);
		number(out, "soundRange", 16, 256);
		number(out, "minDelay", 0, 86_400);
		number(out, "maxDelay", out.getInt("minDelay"), 86_400);
		number(out, "repetitions", 1, 1_000_000);
		number(out, "timeOfDay", 0, 2);
		ListTag entries = new ListTag();
		for (Tag t : in.getList("entries", Tag.TAG_COMPOUND)) {
			CompoundTag entry = ((CompoundTag) t).copy();
			if (valid(entry.getString("name")) && entries.size() < LISTS) {
				number(entry, "volume", 0, 100);
				entries.add(entry);
			}
		}
		out.put("entries", entries);
		return out;
	}

	private static CompoundTag pose(CompoundTag in) {
		CompoundTag out = new CompoundTag();
		out.putString("renderType", "model");
		out.putString("statueEntityName", StatueBlockEntity.creature(in.getString("statueEntityName")) == null ? "" : in.getString("statueEntityName"));
		out.put("overallTransform", transform(in.getCompound("overallTransform"), 360.0F));
		ListTag parts = new ListTag();
		for (Tag t : in.getList("partTransforms", Tag.TAG_COMPOUND)) {
			CompoundTag part = new CompoundTag();
			part.putString("name", ((CompoundTag) t).getString("name"));
			part.put("transform", transform(((CompoundTag) t).getCompound("transform"), Mth.TWO_PI));
			if (parts.size() < LISTS && part.getString("name").length() <= 32 && !part.getCompound("transform").isEmpty()) {
				parts.add(part);
			}
		}
		out.put("partTransforms", parts);
		return out;
	}

	/** Only what differs from nothing, as 1.12.2 stored it. */
	private static CompoundTag transform(CompoundTag in, float turn) {
		CompoundTag out = new CompoundTag();
		for (String axis : List.of("X", "Y", "Z")) {
			float offset = in.getFloat("offset" + axis);
			float rotation = in.getFloat("rotation" + axis);
			if (Float.isFinite(offset) && offset != 0.0F) {
				out.putFloat("offset" + axis, Mth.clamp(offset, -16.0F, 16.0F));
			}
			if (Float.isFinite(rotation) && rotation != 0.0F) {
				out.putFloat("rotation" + axis, rotation % turn);
			}
		}
		float scale = StatueBlockEntity.scale(in);
		if (Float.isFinite(scale) && scale != 1.0F) {
			out.putFloat("scale", Mth.clamp(scale, 0.05F, 16.0F));
		}
		return out;
	}

	private boolean gate(ServerPlayer player, GateEntity gate) {
		if (tag.getBoolean("takeDown")) {
			gate.takeDown(player);
			return true;
		}
		String faction = tag.getString("faction");
		if (faction.isEmpty() || Factions.all().containsKey(faction)) {
			gate.setFaction(faction);
		} else {
			say(player, "settings.no_faction", faction);
		}
		gate.setHealth(tag.getInt("health"));
		String owner = tag.getString("owner").trim();
		if (owner.isEmpty()) {
			gate.setOwner(null, "");
		} else if (!owner.equals(gate.ownerName())) {
			ServerPlayer here = player.server.getPlayerList().getPlayerByName(owner);
			if (here != null) {
				gate.setOwner(here);
			} else if (owner.length() <= 16 && player.server.getProfileCache() != null) { // may ask Mojang, so not on this thread
				player.server.getProfileCache().getAsync(owner).thenAcceptAsync(found -> {
					GameProfile profile = found.orElse(null);
					if (profile == null) {
						say(player, "settings.no_player", owner);
					} else if (!gate.isRemoved()) {
						gate.setOwner(profile.getId(), profile.getName());
					}
				}, player.server);
			} else {
				say(player, "settings.no_player", owner);
			}
		}
		return true;
	}

	private static void number(CompoundTag tag, String key, int min, int max) {
		tag.putInt(key, Mth.clamp(tag.getInt(key), min, Math.max(min, max)));
	}

	private static boolean valid(String id) {
		ResourceLocation parsed = ResourceLocation.tryParse(id);
		return parsed != null && !parsed.getPath().isEmpty();
	}

	private static void say(ServerPlayer player, String key, String what) {
		player.sendSystemMessage(Component.translatable("message.ancientwarfarestructure." + key, what).withStyle(ChatFormatting.RED));
	}
}
