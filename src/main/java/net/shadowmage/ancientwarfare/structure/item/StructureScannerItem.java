package net.shadowmage.ancientwarfare.structure.item;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerPlayer;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenForm;
import java.util.Optional;
import net.minecraft.world.item.component.CustomData;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents.Marked;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import javax.annotation.Nullable;
import java.util.List;

/** Selects an area: corner, corner, entrance. Then a screen names and exports it. The selection lives on the item. */
public class StructureScannerItem extends Item implements KeyItem {
	public static final String FROM = "from";
	public static final String TO = "to";
	public static final String ENTRANCE = "entrance";

	public StructureScannerItem(Properties properties) {
		super(properties);
	}

	@Nullable
	public static BlockPos get(ItemStack stack, String key) {
		Marked marked = stack.get(AWStructureComponents.MARKED);
		return marked == null ? null : (key.equals(FROM) ? marked.from() : key.equals(TO) ? marked.to() : marked.entrance()).orElse(null);
	}

	public static Direction facing(ItemStack stack) {
		Marked marked = stack.get(AWStructureComponents.MARKED);
		return marked == null || marked.facing().getAxis().isVertical() ? Direction.SOUTH : marked.facing();
	}

	/** 0 to 3 of: corner, corner, entrance. */
	public static int step(ItemStack stack) {
		return get(stack, FROM) == null ? 0 : get(stack, TO) == null ? 1 : get(stack, ENTRANCE) == null ? 2 : 3;
	}

	public static CompoundTag settings(ItemStack stack) {
		return stack.getOrDefault(AWStructureComponents.EXPORT_SETTINGS, CustomData.EMPTY).copyTag();
	}

	public static void saveSettings(ItemStack stack, CompoundTag settings) {
		stack.set(AWStructureComponents.EXPORT_SETTINGS, CustomData.of(settings));
	}

	public static boolean inDimension(ItemStack stack, Level level) {
		Marked marked = stack.get(AWStructureComponents.MARKED);
		return marked != null && marked.dimension() == level.dimension();
	}

	/** Null until all three points are set and the name is a valid id. */
	@Nullable
	public static BuildingExporter.Request request(ItemStack stack) {
		CompoundTag s = settings(stack);
		ResourceLocation id = ResourceLocation.tryParse(s.getString("id"));
		if (step(stack) < 3 || id == null || !s.getString("id").contains(":")) {
			return null;
		}
		return new BuildingExporter.Request(get(stack, FROM), get(stack, TO), get(stack, ENTRANCE), facing(stack), id, s.getString("title"), s.getString("author"),
				s.getString("category"), s.getString("faction"), s.getBoolean("entities"), s.getBoolean("contents"), s.getBoolean("construction"),
				s.getBoolean("vanilla"), s.getBoolean("overwrite"), WorldgenForm.toJson(s.getCompound("worldgen")));
	}

	public static void setPoint(ItemStack stack, Level level, String key, BlockPos pos, Direction facing) {
		Optional<BlockPos> at = Optional.of(pos.immutable());
		stack.set(AWStructureComponents.MARKED, new Marked(level.dimension(), key.equals(FROM) ? at : Optional.ofNullable(get(stack, FROM)), key.equals(TO) ? at : Optional.ofNullable(get(stack, TO)),
				key.equals(ENTRANCE) ? at : Optional.ofNullable(get(stack, ENTRANCE)), key.equals(ENTRANCE) ? facing : facing(stack)));
	}

	public static void clear(ItemStack stack) {
		stack.remove(AWStructureComponents.MARKED);
	}

	private static void mark(Player player, ItemStack stack, BlockHitResult hit) {
		if (!inDimension(stack, player.level())) {
			clear(stack);
		}
		int step = step(stack);
		// Corners are the clicked blocks, with sneaking the space before them; the entrance is the open space where a visitor would stand.
		BlockPos pos = step < 2 && !player.isSecondaryUseActive() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
		setPoint(stack, player.level(), step == 0 ? FROM : step == 1 ? TO : ENTRANCE, pos, player.getDirection().getOpposite());
		player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.scanner.set_" + step, pos.toShortString()), true);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		ItemStack stack = context.getItemInHand();
		if (player == null || player.isSecondaryUseActive() || step(stack) == 3) {
			return InteractionResult.PASS; // handled by use()
		}
		if (!context.getLevel().isClientSide && AWStructureNetwork.allowed(player)) {
			mark(player, stack, new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isSecondaryUseActive()) {
			if (!level.isClientSide) {
				clear(stack);
				player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.scanner.cleared"), true);
			}
		} else if (step(stack) == 3 && level.isClientSide) {
			StructureClient.openScanner(hand, stack);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean listensTo(ItemStack stack, int key) {
		return key == 1;
	}

	@Override
	public void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key) {
		BlockHitResult hit = KeyItem.target(player, false);
		if (hit == null || !AWStructureNetwork.allowed(player)) {
			return;
		}
		if (step(stack) == 3) {
			player.displayClientMessage(Component.translatable("tooltip.ancientwarfarestructure.scanner.step_3"), true);
			return;
		}
		mark(player, stack, hit);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.ancientwarfarestructure.scanner.step_" + step(stack)).withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("tooltip.ancientwarfarestructure.scanner.clear").withStyle(ChatFormatting.DARK_GRAY));
	}
}
