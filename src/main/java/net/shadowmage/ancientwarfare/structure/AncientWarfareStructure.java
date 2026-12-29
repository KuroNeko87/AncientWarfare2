package net.shadowmage.ancientwarfare.structure;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

@Mod(AncientWarfareStructure.MOD_ID)
public class AncientWarfareStructure {
	public static final String MOD_ID = "ancientwarfarestructure";

	public AncientWarfareStructure() {
		AWStructureRegistries.register(FMLJavaModLoadingContext.get().getModEventBus());
		AWStructureNetwork.register();
		ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, AWStructureConfig.SPEC, "ancientwarfare-structure-server.toml");
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}
}
