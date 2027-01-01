package net.shadowmage.ancientwarfare.structure.item;

import net.shadowmage.ancientwarfare.core.api.KeyItem;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents.Placing;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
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
import net.neoforged.api.distmarker.Dist;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import javax.annotation.Nullable;
import java.util.List;

/** Previews any structure in the world and places it for testing. */
public class StructureBuilderItem extends Item implements KeyItem {
	public StructureBuilderItem(Properties properties) {
		super(properties);
	}

	@Nullable
	public static ResourceLocation selected(ItemStack stack) {
		return stack.get(AWStructureComponents.BUILDING);
	}

	/** Null until a block has been clicked. */
	@Nullable
	public static Spot spot(ItemStack stack, Level level) {
		Placing placing = stack.getOrDefault(AWStructureComponents.PLACING, Placing.NOWHERE);
		return placing.at().filter(at -> at.dimension() == level.dimension()).map(at -> new Spot(at.pos(), placing.rotation(), mirror(placing))).orElse(null);
	}

	public static void save(ItemStack stack, Level level, Spot spot) {
		stack.set(AWStructureComponents.PLACING, new Placing(Optional.of(GlobalPos.of(level.dimension(), spot.entrance().immutable())), spot.rotation(), spot.mirror() != Mirror.NONE));
	}

	/** Forgets the place, not how the building was turned. */
	public static void forget(ItemStack stack) {
		Placing placing = stack.getOrDefault(AWStructureComponents.PLACING, Placing.NOWHERE);
		stack.set(AWStructureComponents.PLACING, new Placing(Optional.empty(), placing.rotation(), placing.mirror()));
	}

	private static Mirror mirror(Placing placing) {
		return placing.mirror() ? Mirror.FRONT_BACK : Mirror.NONE;
	}

	private static void show(ServerPlayer player, ItemStack stack, UseOnContext context) {
		BuildingDefinition building = AWStructureNetwork.building(player, selected(stack));
		if (building != null) {
			BlockPos at = context.getClickedPos().relative(context.getClickedFace());
			Direction look = context.getHorizontalDirection();
			save(stack, context.getLevel(), Spot.facing(building, at, look, mirror(stack.getOrDefault(AWStructureComponents.PLACING, Placing.NOWHERE))));
			AWStructureNetwork.preview(player, stack);
		}
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		ItemStack stack = context.getItemInHand();
		if (context.getPlayer() == null || context.getPlayer().isSecondaryUseActive() || selected(stack) == null) {
			return InteractionResult.PASS;
		}
		if (context.getPlayer() instanceof ServerPlayer player && AWStructureNetwork.allowed(player)) {
			show(player, stack, context);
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
			StructureClient.openBuilder(hand, stack);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean listensTo(ItemStack stack, int key) {
		return key == 1;
	}

	@Override
	public void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key) {
		if (selected(stack) == null || !AWStructureNetwork.allowed(player)) {
			return;
		}
		UseOnContext at = spot(stack, player.level()) == null ? KeyItem.use(player, hand, stack) : null;
		if (at != null) {
			show(player, stack, at);
		}
		if (spot(stack, player.level()) != null) {
			AWStructureNetwork.place(player, stack);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		ResourceLocation id = selected(stack);
		tooltip.add((id == null ? Component.translatable("tooltip.ancientwarfarestructure.builder.none") : Component.literal(id.toString())).withStyle(ChatFormatting.GRAY));
		if (id != null) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarestructure.builder.use").withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
