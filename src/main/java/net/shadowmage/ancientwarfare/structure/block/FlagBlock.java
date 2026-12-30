package net.shadowmage.ancientwarfare.structure.block;

import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.shadowmage.ancientwarfare.structure.conquest.Conquest;

public class FlagBlock extends DecorBlock implements EntityBlock {
	/** The faction banners that have a picture. */
	public static final java.util.List<String> FACTIONS = java.util.List.of("amazon", "barbarian", "beast", "brigand", "buffloka", "coven", "demon", "dwarf", "elf", "empire", "ent", "evil",
			"giant", "gnome", "good", "gremlin", "guild", "hobbit", "icelord", "ishtari", "klown", "kong", "lizardman", "mindflayer", "minossian", "monster", "nogg", "norska", "orc", "pirate",
			"rakshasa", "reiksgard", "sarkonid", "sealsker", "shakayana", "smingol", "undead", "vampire", "vyncan", "witchbane", "wizardly", "xoltec", "zamurai", "zimba");

	private final boolean protects;

	public FlagBlock(Properties properties, Spec spec, boolean protects) {
		super(properties, spec);
		this.protects = protects;
	}

	/** Whether this is the flag that guards a building, not just a banner. */
	public boolean protects() {
		return protects;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FlagBlockEntity(pos, state);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.ENTITYBLOCK_ANIMATED;
	}

	/** Until someone has claimed the building nobody can take its flag, and then only the owner. */
	@Override
	public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		return protects && !(level.getBlockEntity(pos) instanceof FlagBlockEntity flag && flag.ownedBy(player)) ? 0.0F : super.getDestroyProgress(state, player, level, pos);
	}

	@Override
	protected InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!protects) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof FlagBlockEntity flag) {
			Conquest.claim(server, pos, flag, (ServerPlayer) player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	public static ItemStack of(net.minecraft.world.level.block.Block block, String faction) {
		ItemStack stack = new ItemStack(block);
		CompoundTag tag = new CompoundTag();
		tag.putString("name", faction);
		BlockItem.setBlockEntityData(stack, AWStructureRegistries.FLAG_BE.get(), tag);
		return stack;
	}

	@Override
	public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
		return of(this, level.getBlockEntity(pos) instanceof FlagBlockEntity flag ? flag.faction() : "");
	}
}
