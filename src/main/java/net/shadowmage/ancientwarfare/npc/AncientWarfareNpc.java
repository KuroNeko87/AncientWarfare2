package net.shadowmage.ancientwarfare.npc;

import net.minecraft.world.item.Item;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;

/** Holds the ids of the old NPC module. So far that is the money found in chests. */
@Mod(AncientWarfareNpc.MOD_ID)
public class AncientWarfareNpc {
	public static final String MOD_ID = "ancientwarfarenpc";
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);

	public static final RegistryObject<Item> COIN = ITEMS.register("coin", () -> new CoinItem(new Item.Properties()));

	public AncientWarfareNpc() {
		ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
	}
}
