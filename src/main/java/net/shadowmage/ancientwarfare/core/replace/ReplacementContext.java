package net.shadowmage.ancientwarfare.core.replace;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import javax.annotation.Nullable;

/** Where something is being placed. The seed and origin alone decide every random choice, so a placement always repeats. */
public record ReplacementContext(long seed, BlockPos origin, @Nullable ResourceLocation structure, String category, String faction, int tier,
		@Nullable ResourceLocation dimension, @Nullable Holder<Biome> biome, String difficulty) {

	public static final ReplacementContext NONE = new ReplacementContext(0L, BlockPos.ZERO, null, "", "", 0, null, null, "");

	public static ReplacementContext of(ServerLevel level, BlockPos origin, @Nullable ResourceLocation structure, String category, String faction, int tier) {
		return new ReplacementContext(level.getSeed(), origin, structure, category, faction, tier, level.dimension().location(), level.getBiome(origin),
				level.getDifficulty().getKey());
	}

	boolean biomeMatches(String wanted) {
		if (biome == null) {
			return false;
		}
		return wanted.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, ResourceLocation.parse(wanted.substring(1)))) : biome.is(ResourceLocation.parse(wanted));
	}
}
