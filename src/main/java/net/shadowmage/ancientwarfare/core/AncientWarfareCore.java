package net.shadowmage.ancientwarfare.core;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.bus.api.IEventBus;
import net.shadowmage.ancientwarfare.core.config.AWCompatConfig;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import org.slf4j.Logger;

@Mod(AncientWarfareCore.MOD_ID)
public class AncientWarfareCore {
	public static final String MOD_ID = "ancientwarfare";
	public static final Logger LOG = LogUtils.getLogger();

	public AncientWarfareCore(IEventBus bus, ModContainer container) {
		AWCoreRegistries.register(bus);
		bus.addListener(AWNetwork::register);
		container.registerConfig(ModConfig.Type.SERVER, AWCoreConfig.SPEC, "ancientwarfare-core-server.toml");
		container.registerConfig(ModConfig.Type.SERVER, AWCompatConfig.SPEC, "ancientwarfare-compat-server.toml");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
