package net.shadowmage.ancientwarfare.npc.item;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * A kind of thing and a number, as written on an order. Only a picture: nothing on an order is a real item.
 *
 * @param item one of them, empty if the item does not exist at present
 * @param unknown what was written, if so. It stays on the paper, and nothing is done by it
 */
public record Wanted(ItemStack item, int amount, @Nullable CompoundTag unknown) {
	public static final int MOST = 99_999;
	public static final Codec<Wanted> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.either(ItemStack.SINGLE_ITEM_CODEC, CompoundTag.CODEC).fieldOf("item").forGetter(w -> w.unknown == null ? Either.left(w.item) : Either.right(w.unknown)),
			Codec.intRange(1, MOST).optionalFieldOf("amount", 1).forGetter(Wanted::amount)).apply(i, (item, amount) -> item.map(s -> new Wanted(s, amount, null), t -> new Wanted(ItemStack.EMPTY, amount, t))));

	public Wanted {
		amount = Math.max(1, Math.min(MOST, amount)); // what cannot be saved must not be written
	}

	public static Wanted of(ItemStack stack) {
		return new Wanted(stack.copyWithCount(1), stack.getCount(), null);
	}

	public Wanted with(int amount) {
		return new Wanted(item, amount, unknown);
	}

	public boolean lost() {
		return unknown != null;
	}

	/** As many as are wanted, in one stack that may be larger than such stacks are. */
	public ItemStack stack() {
		return item.copyWithCount(amount);
	}

	public boolean matches(ItemStack stack, boolean anyWear, boolean anyData) {
		if (lost() || !stack.is(item.getItem())) {
			return false;
		}
		if (!anyWear && item.isDamageableItem() && item.getDamageValue() != stack.getDamageValue()) {
			return false;
		}
		return anyData || data(item).equals(data(stack));
	}

	/** All but its wear. */
	private static DataComponentPatch data(ItemStack stack) {
		return stack.isDamageableItem() ? stack.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE) : stack.getComponentsPatch();
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof Wanted w && amount == w.amount && ItemStack.matches(item, w.item) && Objects.equals(unknown, w.unknown);
	}

	@Override
	public int hashCode() {
		return 31 * (31 * ItemStack.hashItemAndComponents(item) + amount) + Objects.hashCode(unknown);
	}
}
