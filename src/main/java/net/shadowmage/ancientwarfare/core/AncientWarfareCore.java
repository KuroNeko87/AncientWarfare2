package net.shadowmage.ancientwarfare.core;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.shadowmage.ancientwarfare.core.config.AWCompatConfig;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import org.slf4j.Logger;

@Mod(AncientWarfareCore.MOD_ID)
public class AncientWarfareCore {
	public static final String MOD_ID = "ancientwarfare";
	public static final Logger LOG = LogUtils.getLogger();

	public AncientWarfareCore() {
		AWCoreRegistries.register(FMLJavaModLoadingContext.get().getModEventBus());
		AWNetwork.register();
		ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, AWCoreConfig.SPEC, "ancientwarfare-core-server.toml");
		ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, AWCompatConfig.SPEC, "ancientwarfare-compat-server.toml");
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}
}
