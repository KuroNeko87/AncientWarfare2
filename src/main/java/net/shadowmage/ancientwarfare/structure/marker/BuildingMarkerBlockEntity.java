package net.shadowmage.ancientwarfare.structure.marker;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Resolution;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

public class BuildingMarkerBlockEntity extends BlockEntity {
	public static final int MAX_COUNT = 16;
	private String id = "";
	private String faction = "";
	private int count = 1;
	/** Set only in exported files. Works the same for our placement, /place, jigsaw pieces and world generation. */
	private boolean armed;

	public BuildingMarkerBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.BUILDING_MARKER_BE.get(), pos, state);
	}

	public MarkerKind kind() {
		return getBlockState().getValue(BuildingMarkerBlock.KIND);
	}

	public String id() {
		return id;
	}

	public String faction() {
		return faction;
	}

	public int count() {
		return count;
	}

	public boolean armed() {
		return armed;
	}

	public void set(MarkerKind kind, String id, String faction, int count) {
		this.id = id;
		this.faction = faction;
		this.count = Mth.clamp(count, 1, MAX_COUNT);
		setChanged();
		if (level != null) {
			level.setBlock(worldPosition, getBlockState().setValue(BuildingMarkerBlock.KIND, kind), Block.UPDATE_ALL);
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
		}
	}

	static void serverTick(Level level, BlockPos pos, BlockState state, BuildingMarkerBlockEntity marker) {
		if (marker.armed) {
			marker.resolve((ServerLevel) level);
		}
	}

	private void resolve(ServerLevel level) {
		MarkerKind kind = kind();
		level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); // first, so that it can never run twice
		ResourceLocation wanted = ResourceLocation.tryParse(id);
		if (wanted == null || id.isEmpty()) {
			return;
		}
		ReplacementContext context = ReplacementContext.of(level, worldPosition, null, "", faction, 0);
		Resolution r = Replacements.resolve(kind == MarkerKind.LOOT ? ReplacementType.LOOT_TABLE : ReplacementType.ENTITY, wanted, java.util.Map.of(), context, worldPosition);
		if (r.empty()) {
			AncientWarfareCore.LOG.info("Building marker at {} left out {} {}: {}", worldPosition.toShortString(), kind.getSerializedName(), wanted, r.status());
			return;
		}
		if (kind == MarkerKind.LOOT) {
			if (level.getBlockEntity(worldPosition.below()) instanceof RandomizableContainerBlockEntity container) {
				container.setLootTable(r.status() == Status.KEPT ? wanted : r.id(), level.getSeed() ^ worldPosition.asLong());
			} else {
				AncientWarfareCore.LOG.warn("Loot marker at {} has no chest or barrel below it", worldPosition.toShortString());
			}
			return;
		}
		EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(r.id());
		for (int i = 0; type != null && i < count; i++) {
			Entity spawned = type.spawn(level, worldPosition, MobSpawnType.STRUCTURE);
			if (spawned instanceof Mob mob) {
				mob.setPersistenceRequired();
			}
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putString("target", id);
		tag.putString("faction", faction);
		tag.putInt("count", count);
		if (armed) {
			tag.putBoolean("armed", true);
		}
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		id = tag.getString("target");
		faction = tag.getString("faction");
		count = Mth.clamp(tag.getInt("count"), 1, MAX_COUNT);
		armed = tag.getBoolean("armed");
	}

	@Override
	public CompoundTag getUpdateTag() {
		return saveWithoutMetadata();
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
