package net.shadowmage.ancientwarfare.structure;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.bus.api.IEventBus;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

@Mod(AncientWarfareStructure.MOD_ID)
public class AncientWarfareStructure {
	public static final String MOD_ID = "ancientwarfarestructure";

	public AncientWarfareStructure(IEventBus bus, ModContainer container) {
		AWStructureRegistries.register(bus);
		bus.addListener(AWStructureNetwork::register);
		container.registerConfig(ModConfig.Type.SERVER, AWStructureConfig.SPEC, "ancientwarfare-structure-server.toml");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
