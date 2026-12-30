package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * A posed creature. The pose is the {@code entityStatueInfo} of 1.12.2: {statueEntityName, overallTransform, partTransforms:[{name, transform}]},
 * a transform being {offsetX, offsetY, offsetZ, rotationX, rotationY, rotationZ, scale}. Offsets are in blocks; the whole figure turns in degrees, its parts in radians.
 */
public class StatueBlockEntity extends FigureBlockEntity {
	public static final String POSE = "entityStatueInfo";
	private CompoundTag pose = new CompoundTag();

	public StatueBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.STATUE_BE.get(), pos, state);
	}

	public CompoundTag pose() {
		return pose;
	}

	public void configure(CompoundTag value) {
		pose = value;
		changed();
	}

	/** On this client only, while somebody is still trying out a pose. */
	public void show(CompoundTag value) {
		pose = value;
	}

	/** The old names were words, such as "Zombie Villager". */
	@Nullable
	public static ResourceLocation creature(String name) {
		return name.isEmpty() ? new ResourceLocation("zombie") : ResourceLocation.tryParse(name.toLowerCase(Locale.ROOT).replace(' ', '_'));
	}

	@Nullable
	@Override
	public ResourceLocation creature() {
		return creature(pose.getString("statueEntityName"));
	}

	public CompoundTag whole() {
		return pose.getCompound("overallTransform");
	}

	public ListTag parts() {
		return pose.getList("partTransforms", Tag.TAG_COMPOUND);
	}

	public static float scale(CompoundTag transform) {
		return transform.contains("scale") ? transform.getFloat("scale") : 1.0F;
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		pose = tag.getCompound(POSE);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.put(POSE, pose);
	}

	@Override
	public AABB getRenderBoundingBox() {
		CompoundTag whole = whole();
		return new AABB(worldPosition).move(whole.getFloat("offsetX"), whole.getFloat("offsetY"), whole.getFloat("offsetZ")).inflate(1.0D + 2.5D * scale(whole));
	}
}
