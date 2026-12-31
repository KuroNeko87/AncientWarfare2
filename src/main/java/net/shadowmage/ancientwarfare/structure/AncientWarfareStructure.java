package net.shadowmage.ancientwarfare.structure;

import net.shadowmage.ancientwarfare.structure.worldgen.Catalog;
import net.shadowmage.ancientwarfare.structure.library.LibraryFolder;
import net.shadowmage.ancientwarfare.structure.library.LibraryConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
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
		bus.addListener(LibraryFolder::find);
		bus.addListener((ModConfigEvent.Reloading event) -> {
			if (event.getConfig().getSpec() == LibraryConfig.SPEC || event.getConfig().getSpec() == AWStructureConfig.SPEC) {
				Catalog.clear();
			}
		});
		container.registerConfig(ModConfig.Type.COMMON, LibraryConfig.SPEC, "ancientwarfare-library-common.toml");
		container.registerConfig(ModConfig.Type.SERVER, AWStructureConfig.SPEC, "ancientwarfare-structure-server.toml");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
