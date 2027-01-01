package net.shadowmage.ancientwarfare.core.loot;

import java.util.List;
import java.util.Map;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.MapCodec;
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
	public static final MapCodec<ReplacedItemEntry> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(ResourceLocation.CODEC.fieldOf("name").forGetter(e -> e.name),
			Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("settings", Map.of()).forGetter(e -> e.settings)).and(singletonFields(i)).apply(i, ReplacedItemEntry::new));

	private final ResourceLocation name;
	/** What the old item said about itself, for rules that ask for it. */
	private final Map<String, String> settings;

	private ReplacedItemEntry(ResourceLocation name, Map<String, String> settings, int weight, int quality, List<LootItemCondition> conditions, List<LootItemFunction> functions) {
		super(weight, quality, conditions, functions);
		this.name = name;
		this.settings = settings;
	}

	@Override
	public LootPoolEntryType getType() {
		return AWCoreRegistries.REPLACED_ITEM_ENTRY.get();
	}

	private Replacements.Resolution resolve() {
		return Replacements.resolve(ReplacementType.ITEM, name, settings, ReplacementContext.NONE, null);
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
}
