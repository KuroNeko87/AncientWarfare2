package net.shadowmage.ancientwarfare.structure.construction;

import net.minecraft.core.GlobalPos;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.Survey;
import net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** A drawn plan. The first click shows where the building will stand and what is missing, the second one on the same spot starts it. */
public class ConstructionPlanItem extends BlockItem {
	public ConstructionPlanItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult place(BlockPlaceContext context) {
		if (context.getLevel().isClientSide || !(context.getPlayer() instanceof ServerPlayer player)) {
			return context.getPlayer() == null ? InteractionResult.FAIL : InteractionResult.CONSUME; // the server knows the building
		}
		ItemStack stack = context.getItemInHand();
		ResourceLocation id = StructureBuilderItem.selected(stack);
		BuildingDefinition building = id == null ? null : AWStructureNetwork.building(player, id);
		if (building == null) {
			return InteractionResult.FAIL;
		}
		if (!building.constructionEnabled() && !player.isCreative()) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.not_constructible").withStyle(ChatFormatting.RED), true);
			return InteractionResult.FAIL;
		}
		ServerLevel level = player.serverLevel();
		BlockPos at = context.getClickedPos();
		Direction look = context.getHorizontalDirection();
		try {
			Spot spot = ConstructionSiteBlockEntity.spot(level, building, at, look, Mirror.NONE);
			BuildPlan plan = new BuildPlan(level, building, spot);
			if (!BuildingPlacer.fitsWorld(level, building, plan.size(), spot)) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.outside_world").withStyle(ChatFormatting.RED), true);
				return InteractionResult.FAIL;
			}
			AWStructureComponents.Shown wanted = new AWStructureComponents.Shown(GlobalPos.of(level.dimension(), at.immutable()), look);
			if (!wanted.equals(stack.get(AWStructureComponents.SHOWN))) {
				stack.set(AWStructureComponents.SHOWN, wanted);
				Survey survey = Survey.of(level, building, spot.entrance());
				AWStructureNetwork.showPreview(player, building, spot);
				List<Component> lines = new ArrayList<>(ConstructionSiteBlockEntity.describe(survey));
				if (lines.size() > 14) {
					int more = lines.size() - 13;
					lines = new ArrayList<>(lines.subList(0, 13));
					lines.add(Component.translatable("message.ancientwarfarestructure.report.more", more).withStyle(ChatFormatting.GRAY));
				}
				lines.add(Component.translatable("message.ancientwarfarestructure.click_again").withStyle(ChatFormatting.GREEN));
				AWStructureNetwork.messages(player, lines);
				return InteractionResult.CONSUME;
			}
			if (Survey.of(level, building, spot.entrance()).refusal() != null) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.not_constructible").withStyle(ChatFormatting.RED), true);
				return InteractionResult.FAIL;
			}
			InteractionResult result = super.place(context);
			if (result.consumesAction() && level.getBlockEntity(at) instanceof ConstructionSiteBlockEntity site) {
				site.begin(player, plan);
				stack.remove(AWStructureComponents.SHOWN);
				AWStructureNetwork.clearPreview(player);
			}
			return result;
		}
		catch (IOException | RuntimeException e) {
			AncientWarfareCore.LOG.error("Could not start building {}", id, e);
			AWStructureNetwork.messages(player, List.of(Component.translatable("message.ancientwarfarestructure.unreadable", id.toString(), String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED)));
			return InteractionResult.FAIL;
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		ResourceLocation id = StructureBuilderItem.selected(stack);
		tooltip.add((id == null ? Component.translatable("tooltip.ancientwarfarestructure.plan.none") : Component.literal(id.toString())).withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("tooltip.ancientwarfarestructure.plan.use").withStyle(ChatFormatting.DARK_GRAY));
	}
}
