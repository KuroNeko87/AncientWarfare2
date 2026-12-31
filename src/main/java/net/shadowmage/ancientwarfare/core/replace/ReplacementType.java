package net.shadowmage.ancientwarfare.core.replace;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.function.Supplier;

/** Every kind of ID a rule can replace. "weapon" and "armor" are items; "spawner" contents are entities. */
public enum ReplacementType {
	BLOCK(() -> BuiltInRegistries.BLOCK),
	ITEM(() -> BuiltInRegistries.ITEM),
	ENTITY(() -> BuiltInRegistries.ENTITY_TYPE),
	FLUID(() -> BuiltInRegistries.FLUID),
	ENCHANTMENT(null),
	EFFECT(() -> BuiltInRegistries.MOB_EFFECT),
	POTION(() -> BuiltInRegistries.POTION),
	PROFESSION(() -> BuiltInRegistries.VILLAGER_PROFESSION),
	/** Iron's Spells' own registry, looked up by name so that nothing here links to that mod. */
	SPELL(() -> BuiltInRegistries.REGISTRY.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spells"))),
	BIOME(null),
	LOOT_TABLE(null),
	RECIPE(null);

	@Nullable
	private final Supplier<Registry<?>> registry;

	ReplacementType(@Nullable Supplier<Registry<?>> registry) {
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
			Registry<?> found = registry.get();
			return found != null && found.containsKey(found.resolve(id)); // a renamed one exists too
		}
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server == null) {
			return false;
		}
		return switch (this) {
			case BIOME -> server.registryAccess().registryOrThrow(Registries.BIOME).containsKey(id);
			case ENCHANTMENT -> server.registryAccess().registryOrThrow(Registries.ENCHANTMENT).containsKey(id);
			case LOOT_TABLE -> server.reloadableRegistries().getKeys(Registries.LOOT_TABLE).contains(id);
			default -> server.getRecipeManager().byKey(id).isPresent();
		};
	}
}
