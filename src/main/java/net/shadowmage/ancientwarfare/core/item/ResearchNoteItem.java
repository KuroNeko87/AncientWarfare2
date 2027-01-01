package net.shadowmage.ancientwarfare.core.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.FMLEnvironment;
import net.shadowmage.ancientwarfare.core.init.AWComponents;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.ResearchData;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;
import net.shadowmage.ancientwarfare.core.research.ResearchGoals;

import java.util.List;

/** Found in chests. Teaches its goal to whoever reads it, whatever he knew before; who knows it already gets on with what he is researching. */
public class ResearchNoteItem extends Item {
	public ResearchNoteItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(ResourceLocation goal) {
		ItemStack stack = new ItemStack(AWCoreRegistries.RESEARCH_NOTE.get());
		stack.set(AWComponents.RESEARCH, goal);
		return stack;
	}

	/** One for each goal there is, for the creative tab. */
	public static List<ItemStack> all() {
		return ClientResearch.goals().keySet().stream().sorted().map(ResearchNoteItem::of).toList();
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		ResourceLocation goal = stack.get(AWComponents.RESEARCH);
		if (goal == null) {
			return InteractionResultHolder.pass(stack);
		}
		if (player instanceof ServerPlayer reader && ResearchGoals.all().containsKey(goal)) {
			ResearchData data = ResearchData.get(reader.server);
			if (data.complete(reader.server, reader.getUUID(), goal)) {
				reader.sendSystemMessage(Component.translatable("guistrings.research.learned_from_item", ResearchGoal.name(goal)));
				stack.consume(1, reader);
			} else if (data.addProgress(reader.server, reader.getUUID(), ResearchGoals.all().get(goal).time() / 4)) {
				reader.sendSystemMessage(Component.translatable("guistrings.research.added_progress", ResearchGoal.name(goal)));
				stack.consume(1, reader);
			}
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		ResourceLocation goal = stack.get(AWComponents.RESEARCH);
		if (goal == null) {
			return;
		}
		tooltip.add(ResearchGoal.name(goal).withStyle(ChatFormatting.GRAY));
		if (FMLEnvironment.dist.isClient()) {
			boolean known = ClientResearch.knows(goal);
			tooltip.add(Component.translatable("guistrings.research." + (known ? "known_research" : "unknown_research")).withStyle(ChatFormatting.GRAY));
			tooltip.add(Component.translatable("guistrings.research." + (known ? "click_to_add_progress" : "click_to_learn")).withStyle(ChatFormatting.GRAY));
		}
	}
}
