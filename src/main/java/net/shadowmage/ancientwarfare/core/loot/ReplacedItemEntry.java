package net.shadowmage.ancientwarfare.core.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;

import java.util.function.Consumer;

/**
 * "ancientwarfare:item": an item that may not exist. It is looked up through the replacement rules each time loot is rolled; if nothing stands
 * in for it the entry does not take part, so the other entries of its pool come more often instead of the pool coming up empty.
 */
public class ReplacedItemEntry extends LootPoolSingletonContainer {
	private final ResourceLocation name;

	private ReplacedItemEntry(ResourceLocation name, int weight, int quality, LootItemCondition[] conditions, LootItemFunction[] functions) {
		super(weight, quality, conditions, functions);
		this.name = name;
	}

	@Override
	public LootPoolEntryType getType() {
		return AWCoreRegistries.REPLACED_ITEM_ENTRY.get();
	}

	private Replacements.Resolution resolve() {
		return Replacements.resolve(ReplacementType.ITEM, name, ReplacementContext.NONE);
	}

	@Override
	public boolean expand(LootContext context, Consumer<LootPoolEntry> out) {
		return !resolve().empty() && super.expand(context, out);
	}

	@Override
	protected void createItemStack(Consumer<ItemStack> out, LootContext context) {
		Replacements.Resolution r = resolve();
		if (!r.empty()) {
			out.accept(new ItemStack(BuiltInRegistries.ITEM.get(r.id())));
		}
	}

	public static class Serializer extends LootPoolSingletonContainer.Serializer<ReplacedItemEntry> {
		@Override
		public void serializeCustom(JsonObject json, ReplacedItemEntry entry, JsonSerializationContext context) {
			super.serializeCustom(json, entry, context);
			json.addProperty("name", entry.name.toString());
		}

		@Override
		protected ReplacedItemEntry deserialize(JsonObject json, JsonDeserializationContext context, int weight, int quality, LootItemCondition[] conditions, LootItemFunction[] functions) {
			return new ReplacedItemEntry(new ResourceLocation(GsonHelper.getAsString(json, "name")), weight, quality, conditions, functions);
		}
	}
}
