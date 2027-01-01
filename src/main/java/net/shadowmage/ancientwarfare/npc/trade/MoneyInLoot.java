package net.shadowmage.ancientwarfare.npc.trade;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.shadowmage.ancientwarfare.core.compat.numismatic.Numismatic;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;

/** Coins of Ancient Warfare in chests and pockets become those of the chosen provider. What a pile of coins drops stays what was laid down. */
public class MoneyInLoot extends LootModifier {
	public static final MapCodec<MoneyInLoot> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, MoneyInLoot::new));

	public MoneyInLoot(LootItemCondition[] conditions) {
		super(conditions);
	}

	@Override
	protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
		if (!Money.foreign() || context.hasParam(LootContextParams.BLOCK_STATE)) {
			return loot;
		}
		ObjectArrayList<ItemStack> out = new ObjectArrayList<>();
		for (ItemStack stack : loot) {
			if (stack.is(AncientWarfareNpc.COIN.get()) && Money.is(stack)) {
				out.addAll(Numismatic.coins(Money.value(stack)));
			} else {
				out.add(stack);
			}
		}
		return out;
	}

	@Override
	public MapCodec<? extends IGlobalLootModifier> codec() {
		return CODEC;
	}
}
