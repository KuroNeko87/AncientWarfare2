package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class ColoredBlock extends DecorBlock implements EntityBlock {
	private final boolean candle;

	public ColoredBlock(Properties properties, Spec spec, boolean candle) {
		super(properties, spec);
		this.candle = candle;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ColoredBlockEntity(pos, state);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (candle && level.getBlockEntity(pos) instanceof ColoredBlockEntity be) {
			double x = pos.getX() + 0.5D;
			double y = pos.getY() + 0.7D;
			double z = pos.getZ() + 0.5D;
			if (be.smoke()) {
				level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0D, 0.0D, 0.0D);
			} else if (be.flame() < 0) {
				level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0.0D, 0.0D, 0.0D);
			} else {
				level.addParticle(new DustParticleOptions(Vec3.fromRGB24(be.flame()).toVector3f(), 0.7F), x, y, z, 0.0D, 0.0D, 0.0D);
			}
		}
	}

	@Override
	public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
		ItemStack stack = new ItemStack(this);
		if (level.getBlockEntity(pos) instanceof ColoredBlockEntity be) {
			BlockItem.setBlockEntityData(stack, be.getType(), be.saveCustomOnly(level.registryAccess()));
		}
		return stack;
	}
}
