package net.shadowmage.ancientwarfare.core.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.client.BookScreen;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

import java.util.List;

/** The book about everything. Whoever makes something of this mod for the first time gets one. */
@EventBusSubscriber(modid = AncientWarfareCore.MOD_ID)
public class ManualItem extends Item {
	private static final String GIVEN = "ancientwarfare_manual";

	public ManualItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide) {
			BookScreen.openManual();
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.ancientwarfare.manual.tooltip").withStyle(ChatFormatting.GRAY));
	}

	@SubscribeEvent
	public static void crafted(PlayerEvent.ItemCraftedEvent event) {
		ItemStack made = event.getCrafting();
		if (!(event.getEntity() instanceof ServerPlayer player) || made.is(AWCoreRegistries.MANUAL.get()) || !made.getItemHolder().unwrapKey().map(k -> k.location().getNamespace().startsWith("ancientwarfare")).orElse(false)
				|| !AWCoreConfig.GIVE_MANUAL.get()) {
			return;
		}
		CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG); // also after death
		if (!kept.getBoolean(GIVEN)) {
			kept.putBoolean(GIVEN, true);
			player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
			ItemEntity manual = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), new ItemStack(AWCoreRegistries.MANUAL.get()));
			manual.setNoPickUpDelay();
			player.level().addFreshEntity(manual);
		}
	}
}
