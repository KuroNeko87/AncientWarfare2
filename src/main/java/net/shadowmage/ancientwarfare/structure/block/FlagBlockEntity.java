package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.Team;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.util.UUID;

/** Banner of a faction. The one that guards a building also knows who has claimed it. */
public class FlagBlockEntity extends SyncedBlockEntity {
	private String faction = "";
	@Nullable
	private UUID owner;
	private String ownerName = "";

	public FlagBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.FLAG_BE.get(), pos, state);
	}

	public String faction() {
		return faction;
	}

	@Nullable
	public UUID owner() {
		return owner;
	}

	public String ownerName() {
		return ownerName;
	}

	public void setOwner(ServerPlayer player) {
		owner = player.getUUID();
		ownerName = player.getGameProfile().getName();
		changed();
	}

	/** The owner, and whoever is on the owner's scoreboard team. */
	public boolean ownedBy(Player player) {
		if (owner == null) {
			return false;
		}
		Team team = player.getTeam();
		return owner.equals(player.getUUID()) || team != null && team.getPlayers().contains(ownerName);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		faction = tag.getString("name");
		owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
		ownerName = tag.getString("ownerName");
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putString("name", faction);
		if (owner != null) {
			tag.putUUID("owner", owner);
			tag.putString("ownerName", ownerName);
		}
	}

	/** Where its picture can be seen. */
	public AABB renderBox() {
		return new AABB(worldPosition).expandTowards(0.0D, 2.0D, 0.0D);
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		offerTo(components, "name");
	}
}
