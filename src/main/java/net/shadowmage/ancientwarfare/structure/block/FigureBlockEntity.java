package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

import javax.annotation.Nullable;

/** A block that shows a creature. The creature exists only to be drawn; it is in no world and never ticks. */
public abstract class FigureBlockEntity extends SyncedBlockEntity {
	@Nullable
	private Entity figure;
	@Nullable
	private ResourceLocation made;

	protected FigureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Nullable
	public abstract ResourceLocation creature();

	/** For the client. Null if there is none, or none that can be made. */
	@Nullable
	public Entity figure() {
		ResourceLocation wanted = creature();
		if (level == null || wanted == null) {
			return null;
		}
		if (!wanted.equals(made)) {
			made = wanted; // tried once, even if it fails
			figure = null;
			try {
				figure = BuiltInRegistries.ENTITY_TYPE.getOptional(wanted).map(t -> t.create(level)).orElse(null);
				if (figure != null) {
					figure.setPos(worldPosition.getCenter());
					figure.setSilent(true);
				}
			}
			catch (RuntimeException e) {
				AncientWarfareCore.LOG.error("{} cannot be shown as a figure", wanted, e);
			}
		}
		return figure;
	}
}
