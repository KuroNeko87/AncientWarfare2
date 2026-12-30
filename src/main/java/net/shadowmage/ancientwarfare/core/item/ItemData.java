package net.shadowmage.ancientwarfare.core.item;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

/** Item stacks as saved data: {id, count, components}, the way Minecraft writes them itself. */
public final class ItemData {
	private ItemData() {}

	/** Empty for nothing, and for an item that is not in this game. */
	public static ItemStack read(CompoundTag tag, HolderLookup.Provider registries) {
		return ItemStack.parseOptional(registries, tag);
	}

	public static CompoundTag write(ItemStack stack, HolderLookup.Provider registries) {
		return stack.isEmpty() ? new CompoundTag() : (CompoundTag) stack.save(registries, new CompoundTag());
	}

	/** What the item gives the block entity it is placed as. */
	public static CompoundTag blockEntity(ItemStack stack) {
		return stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
	}

	/** The components of a file, kept as they are until there is a world that knows its enchantments and other registries. */
	public static CompoundTag components(JsonElement json) {
		if (json.isJsonObject() && JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, json) instanceof CompoundTag tag) {
			return tag;
		}
		throw new JsonParseException("components must be an object, such as {\"minecraft:damage\": 5}");
	}

	public static JsonElement json(Tag components) {
		return NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, components);
	}

	/** Gives the item these components. What this game cannot read is reported and left out. */
	public static void apply(ItemStack stack, CompoundTag components, HolderLookup.Provider registries) {
		DataComponentPatch.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), components)
				.resultOrPartial(e -> AncientWarfareCore.LOG.warn("Components of {}: {}", stack.getItem(), e)).ifPresent(stack::applyComponents);
	}
}
