package net.shadowmage.ancientwarfare.structure.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import javax.annotation.Nullable;
import java.util.List;

/** Previews any structure in the world and places it for testing. */
public class StructureBuilderItem extends Item {
	public StructureBuilderItem(Properties properties) {
		super(properties);
	}

	@Nullable
	public static ResourceLocation selected(ItemStack stack) {
		String id = stack.hasTag() ? stack.getTag().getString("building") : "";
		return id.isEmpty() ? null : ResourceLocation.tryParse(id);
	}

	/** Null until a block has been clicked. */
	@Nullable
	public static Spot spot(ItemStack stack, Level level) {
		CompoundTag at = stack.getTagElement("at");
		if (at == null || !stack.getTag().getString("dimension").equals(level.dimension().location().toString())) {
			return null;
		}
		return new Spot(NbtUtils.readBlockPos(at), Rotation.values()[stack.getTag().getInt("rotation") & 3], stack.getTag().getBoolean("mirror") ? Mirror.FRONT_BACK : Mirror.NONE);
	}

	public static void save(ItemStack stack, Level level, Spot spot) {
		CompoundTag tag = stack.getOrCreateTag();
		tag.put("at", NbtUtils.writeBlockPos(spot.entrance()));
		tag.putString("dimension", level.dimension().location().toString());
		tag.putInt("rotation", spot.rotation().ordinal());
		tag.putBoolean("mirror", spot.mirror() != Mirror.NONE);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		ItemStack stack = context.getItemInHand();
		if (context.getPlayer() == null || context.getPlayer().isSecondaryUseActive() || selected(stack) == null) {
			return InteractionResult.PASS;
		}
		if (context.getPlayer() instanceof ServerPlayer player && AWStructureNetwork.allowed(player)) {
			BuildingDefinition building = AWStructureNetwork.building(player, selected(stack));
			if (building != null) {
				BlockPos at = context.getClickedPos().relative(context.getClickedFace());
				Direction look = context.getHorizontalDirection();
				save(stack, context.getLevel(), Spot.facing(building, at, look, stack.getTag().getBoolean("mirror") ? Mirror.FRONT_BACK : Mirror.NONE));
				AWStructureNetwork.preview(player, stack);
			}
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isSecondaryUseActive() && selected(stack) != null) {
			if (player instanceof ServerPlayer server && AWStructureNetwork.allowed(server)) {
				AWStructureNetwork.place(server, stack);
			}
		} else if (level.isClientSide) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StructureClient.openBuilder(hand, stack));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		ResourceLocation id = selected(stack);
		tooltip.add((id == null ? Component.translatable("tooltip.ancientwarfarestructure.builder.none") : Component.literal(id.toString())).withStyle(ChatFormatting.GRAY));
		if (id != null) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarestructure.builder.use").withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
