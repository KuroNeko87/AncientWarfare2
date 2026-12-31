package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One line of the lists that storage, interfaces, stock viewers and linkers have.
 *
 * @param item one of them, or empty
 * @param amount how many an interface keeps, or a linker compares with
 * @param sign how a linker compares
 * @param seen how many the warehouse has, for viewers and linkers
 */
public record Filter(ItemStack item, int amount, Sign sign, int seen) {
	public static final StreamCodec<RegistryFriendlyByteBuf, Filter> STREAM = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, Filter::item, ByteBufCodecs.VAR_INT, Filter::amount,
			ByteBufCodecs.idMapper(i -> Sign.values()[Math.floorMod(i, Sign.values().length)], Sign::ordinal), Filter::sign, ByteBufCodecs.VAR_INT, Filter::seen, Filter::new);
	public static final int MOST = 1_000_000;

	public enum Sign {
		EQUAL("="), MORE(">"), LESS("<"), AT_LEAST("≥"), AT_MOST("≤");

		public final String text;

		Sign(String text) {
			this.text = text;
		}
	}

	public static Filter empty(int amount) {
		return new Filter(ItemStack.EMPTY, amount, Sign.EQUAL, 0);
	}

	public boolean fits(ItemStack stack) {
		return !item.isEmpty() && ItemStack.isSameItemSameComponents(item, stack);
	}

	public Filter with(ItemStack stack) {
		return new Filter(stack.copyWithCount(1), amount, sign, 0);
	}

	public Filter with(int amount) {
		return new Filter(item, Math.clamp(amount, 0, MOST), sign, seen);
	}

	public Filter with(Sign sign) {
		return new Filter(item, amount, sign, seen);
	}

	public Filter counted(int seen) {
		return seen == this.seen ? this : new Filter(item, amount, sign, seen);
	}

	/** As in 1.12.2, a comparison with 0 is never true. */
	public boolean isTrue() {
		return amount != 0 && switch (sign) {
			case EQUAL -> seen == amount;
			case MORE -> seen > amount;
			case LESS -> seen < amount;
			case AT_LEAST -> seen >= amount;
			case AT_MOST -> seen <= amount;
		};
	}

	/** Stacks do not compare by themselves. */
	public boolean same(Filter other) {
		return amount == other.amount && sign == other.sign && seen == other.seen && ItemStack.matches(item, other.item);
	}

	CompoundTag save(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		if (!item.isEmpty()) {
			tag.put("item", item.save(registries));
		}
		tag.putInt("amount", amount);
		tag.putByte("sign", (byte) sign.ordinal());
		tag.putInt("seen", seen);
		return tag;
	}

	static Filter load(CompoundTag tag, HolderLookup.Provider registries) {
		return new Filter(ItemStack.parseOptional(registries, tag.getCompound("item")), Math.clamp(tag.getInt("amount"), 0, MOST), Sign.values()[Math.floorMod(tag.getByte("sign"), Sign.values().length)], Math.max(0, tag.getInt("seen")));
	}
}
