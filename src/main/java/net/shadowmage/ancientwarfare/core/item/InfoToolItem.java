package net.shadowmage.ancientwarfare.core.item;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.core.init.AWComponents;
import net.shadowmage.ancientwarfare.core.menu.InfoMenu;

import java.util.List;
import java.util.Locale;

/** Tells authors of datapacks the names of blocks and items, in words, as JSON, or as an entry of a loot table. A click on what it says copies it. */
public class InfoToolItem extends Item {
	public enum Mode implements StringRepresentable {
		INFO, JSON, LOOT_ENTRY;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public InfoToolItem(Properties properties) {
		super(properties);
	}

	public static Mode mode(ItemStack tool) {
		return tool.getOrDefault(AWComponents.INFO_MODE, Mode.INFO);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack tool = player.getItemInHand(hand);
		if (!level.isClientSide) {
			BlockHitResult hit = KeyItem.target(player, true);
			if (hit != null) {
				BlockState state = level.getBlockState(hit.getBlockPos());
				if (mode(tool) == Mode.LOOT_ENTRY) {
					tell(player, Mode.LOOT_ENTRY, state.getCloneItemStack(hit, level, hit.getBlockPos(), player));
				} else {
					tell(player, mode(tool) == Mode.INFO ? state.toString().replaceAll("^Block\\{|}", "") : text(block(state)));
				}
			} else if (player.isSecondaryUseActive()) {
				tool.set(AWComponents.INFO_MODE, Mode.values()[(mode(tool).ordinal() + 1) % Mode.values().length]);
				player.displayClientMessage(modeText(tool), true);
			} else {
				player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new InfoMenu(id, inventory), tool.getHoverName()));
			}
		}
		return InteractionResultHolder.sidedSuccess(tool, level.isClientSide);
	}

	public static void tell(Player player, Mode mode, ItemStack stack) {
		if (!stack.isEmpty()) {
			HolderLookup.Provider registries = player.registryAccess();
			tell(player, mode == Mode.INFO ? stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()) + (stack.getComponentsPatch().isEmpty() ? "" : " " + components(stack, registries))
					: text(mode == Mode.JSON ? ItemStack.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), stack).getOrThrow() : lootEntry(stack, registries)));
		}
	}

	private static void tell(Player player, String text) {
		player.sendSystemMessage(Component.literal(text).withStyle(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, text)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.copy.click")))));
	}

	private static String text(JsonElement json) {
		return new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create().toJson(json);
	}

	private static JsonElement block(BlockState state) {
		return BlockState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
	}

	private static JsonElement components(ItemStack stack, HolderLookup.Provider registries) {
		return DataComponentPatch.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), stack.getComponentsPatch()).getOrThrow();
	}

	public static JsonObject lootEntry(ItemStack stack, HolderLookup.Provider registries) {
		JsonObject entry = new JsonObject();
		entry.addProperty("type", "minecraft:item");
		entry.addProperty("name", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		entry.addProperty("weight", 1);
		JsonArray functions = new JsonArray();
		JsonObject count = new JsonObject();
		count.addProperty("function", "minecraft:set_count");
		count.addProperty("count", 1);
		functions.add(count);
		if (!stack.getComponentsPatch().isEmpty()) {
			JsonObject more = new JsonObject();
			more.addProperty("function", "minecraft:set_components");
			more.add("components", components(stack, registries));
			functions.add(more);
		}
		entry.add("functions", functions);
		return entry;
	}

	private static Component modeText(ItemStack tool) {
		return Component.translatable("gui.ancientwarfare.info_tool." + mode(tool).getSerializedName());
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(modeText(stack).copy().withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("gui.ancientwarfare.info_tool.use").withStyle(ChatFormatting.DARK_GRAY));
	}
}
