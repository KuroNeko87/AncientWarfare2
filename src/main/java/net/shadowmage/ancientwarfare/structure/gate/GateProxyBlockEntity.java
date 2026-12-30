package net.shadowmage.ancientwarfare.structure.gate;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.util.UUID;

/** Remembers its gate, and goes away when the gate has been gone for a while although its chunk is loaded. */
public class GateProxyBlockEntity extends BlockEntity {
	private static final int CHECK = 40;
	@Nullable
	private UUID gate;
	private int checks;
	private int wait = CHECK;

	public GateProxyBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.GATE_PROXY_BE.get(), pos, state);
	}

	void setGate(GateEntity entity) {
		checks = 0;
		if (!entity.getUUID().equals(gate)) {
			gate = entity.getUUID();
			setChanged();
		}
	}

	@Nullable
	GateEntity gate() {
		return gate != null && level instanceof ServerLevel server && server.getEntity(gate) instanceof GateEntity entity ? entity : null;
	}

	void tick() {
		if (--wait > 0) {
			return;
		}
		wait = CHECK;
		if (gate() != null) {
			checks = 0;
		} else if (((ServerLevel) level).isPositionEntityTicking(worldPosition) && ++checks > 5) {
			level.removeBlock(worldPosition, false);
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		gate = tag.hasUUID("gate") ? tag.getUUID("gate") : null;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (gate != null) {
			tag.putUUID("gate", gate);
		}
	}
}
