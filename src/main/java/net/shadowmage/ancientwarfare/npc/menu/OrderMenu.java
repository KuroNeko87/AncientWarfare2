package net.shadowmage.ancientwarfare.npc.menu;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.menu.HeldMenu;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.NpcComponents;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;

/**
 * A routing or trade order and the things of whoever writes it, to be copied onto the paper. The screen writes and sends the whole text.
 * It may say anything: what a courier or trader may do is asked when he does it, and things on paper are pictures.
 */
public class OrderMenu extends HeldMenu {
	/** In bytes, roughly. */
	private static final int LONGEST = 200_000;

	public OrderMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
		super(AncientWarfareNpc.ORDER_MENU.get(), id, inventory, buf.readVarInt(), ItemStack.STREAM_CODEC.decode(buf));
		playerSlots(inventory, 47, 153);
	}

	public OrderMenu(int id, Inventory inventory, int held) {
		super(AncientWarfareNpc.ORDER_MENU.get(), id, inventory, held);
		playerSlots(inventory, 47, 153);
	}

	public static void open(Player player, InteractionHand hand) {
		if (!player.level().isClientSide) {
			int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40;
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new OrderMenu(id, inventory, slot), player.getItemInHand(hand).getHoverName()), buf -> {
				buf.writeVarInt(slot);
				ItemStack.STREAM_CODEC.encode(buf, player.getItemInHand(hand));
			});
		}
	}

	public ItemStack paper() {
		return thing;
	}

	/** Server. */
	public <T> void write(DataComponentType<T> type, Codec<T> codec, T text) {
		if (!stillValid(player) || !(thing.getItem() instanceof OrderItem order) || (type == NpcComponents.ROUTE.get() ? order.kind != OrderItem.Kind.ROUTE : order.kind != OrderItem.Kind.TRADE)) {
			return;
		}
		int size = codec.encodeStart(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), text).mapOrElse(net.minecraft.nbt.Tag::sizeInBytes, e -> Integer.MAX_VALUE);
		if (size > LONGEST) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.order_too_long"), true);
		} else {
			thing.set(type, text);
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}
}
