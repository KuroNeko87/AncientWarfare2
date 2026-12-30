package net.shadowmage.ancientwarfare.core.research;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

public record CountedIngredient(Ingredient ingredient, int count) {
	public static CountedIngredient fromJson(JsonObject json) {
		int count = GsonHelper.getAsInt(json, "count", 1);
		if (count < 1 || count > 576) {
			throw new JsonSyntaxException("count must be between 1 and 576, found " + count);
		}
		return new CountedIngredient(Ingredient.CODEC_NONEMPTY.parse(JsonOps.INSTANCE, GsonHelper.getNonNull(json, "ingredient")).getOrThrow(JsonSyntaxException::new), count);
	}

	public static CountedIngredient read(RegistryFriendlyByteBuf buf) {
		return new CountedIngredient(Ingredient.CONTENTS_STREAM_CODEC.decode(buf), buf.readVarInt());
	}

	public void write(RegistryFriendlyByteBuf buf) {
		Ingredient.CONTENTS_STREAM_CODEC.encode(buf, ingredient);
		buf.writeVarInt(count);
	}

	/** Removes everything or nothing. Only trusts what the handler says it will really extract. */
	public static boolean consumeAll(IItemHandler handler, List<CountedIngredient> needed) {
		int slots = handler.getSlots();
		int[] available = new int[slots];
		int[] take = new int[slots];
		for (int i = 0; i < slots; i++) {
			ItemStack stack = handler.getStackInSlot(i);
			available[i] = stack.isEmpty() ? 0 : handler.extractItem(i, stack.getCount(), true).getCount();
		}
		for (CountedIngredient need : needed) {
			int left = need.count;
			for (int i = 0; i < slots && left > 0; i++) {
				int n = Math.min(left, available[i] - take[i]);
				if (n > 0 && need.ingredient.test(handler.getStackInSlot(i))) {
					take[i] += n;
					left -= n;
				}
			}
			if (left > 0) {
				return false;
			}
		}
		for (int i = 0; i < slots; i++) {
			if (take[i] > 0) {
				handler.extractItem(i, take[i], false);
			}
		}
		return true;
	}
}
