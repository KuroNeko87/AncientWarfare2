package net.shadowmage.ancientwarfare.core.replace;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.RegistryManager;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.function.Supplier;

/** Every kind of ID a rule can replace. "weapon" and "armor" are items; "spawner" contents are entities. */
public enum ReplacementType {
	BLOCK(() -> ForgeRegistries.BLOCKS),
	ITEM(() -> ForgeRegistries.ITEMS),
	ENTITY(() -> ForgeRegistries.ENTITY_TYPES),
	FLUID(() -> ForgeRegistries.FLUIDS),
	ENCHANTMENT(() -> ForgeRegistries.ENCHANTMENTS),
	EFFECT(() -> ForgeRegistries.MOB_EFFECTS),
	POTION(() -> ForgeRegistries.POTIONS),
	PROFESSION(() -> ForgeRegistries.VILLAGER_PROFESSIONS),
	/** Iron's Spells' own registry, looked up by name so that nothing here links to that mod. */
	SPELL(() -> RegistryManager.ACTIVE.getRegistry(new ResourceLocation("irons_spellbooks", "spells"))),
	BIOME(null),
	LOOT_TABLE(null),
	RECIPE(null);

	@Nullable
	private final Supplier<IForgeRegistry<?>> registry;

	ReplacementType(@Nullable Supplier<IForgeRegistry<?>> registry) {
		this.registry = registry;
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static ReplacementType byKey(String key) {
		return switch (key) {
			case "weapon", "armor", "equipment", "crop_item" -> ITEM;
			case "crop", "block_entity" -> BLOCK;
			case "spawner" -> ENTITY;
			default -> {
				for (ReplacementType type : values()) {
					if (type.key().equals(key)) {
						yield type;
					}
				}
				throw new IllegalArgumentException("unknown type '" + key + "'");
			}
		};
	}

	/** Data-driven types can only be checked while a server runs; before that they count as missing. */
	public boolean exists(ResourceLocation id) {
		if (registry != null) {
			IForgeRegistry<?> found = registry.get();
			return found != null && found.containsKey(id);
		}
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server == null) {
			return false;
		}
		return switch (this) {
			case BIOME -> server.registryAccess().registryOrThrow(Registries.BIOME).containsKey(id);
			case LOOT_TABLE -> server.getLootData().getElementOptional(LootDataType.TABLE, id).isPresent();
			default -> server.getRecipeManager().byKey(id).isPresent();
		};
	}
}
