package net.shadowmage.ancientwarfare.structure.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

/** "set_biome": the land a building stands on gets a biome of its own, for its light, its weather and its animals. */
public final class BiomeChange {
	private BiomeChange() {}

	/** Today's, or the first that the tag ancientwarfare:legacy/... names for one of 1.12.2. Null if there is none. */
	@Nullable
	public static Holder<Biome> find(ServerLevel level, String name) {
		String clean = name.trim().toLowerCase(Locale.ROOT);
		while (clean.startsWith("minecraft:minecraft:")) { // a slip in seven buildings
			clean = clean.substring(10);
		}
		ResourceLocation id = ResourceLocation.tryParse(clean);
		if (id == null || id.getPath().isEmpty()) {
			return null;
		}
		Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
		Optional<Holder.Reference<Biome>> now = biomes.getHolder(ResourceKey.create(Registries.BIOME, id));
		if (now.isPresent()) {
			return now.get();
		}
		Optional<HolderSet.Named<Biome>> old = biomes.getTag(TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(AncientWarfareCore.MOD_ID, "legacy/" + id.getNamespace() + "/" + id.getPath())));
		if (old.isEmpty() || old.get().size() == 0) {
			AncientWarfareCore.LOG.warn("No biome {}", id);
			return null;
		}
		return old.get().get(0);
	}

	/** From the bottom of the building to the sky, in steps of four blocks because biomes have no finer ones. Not where there is water on top, as in 1.12.2. */
	public static void apply(ServerLevel level, BoundingBox box, Holder<Biome> biome) {
		List<ChunkAccess> changed = new ArrayList<>();
		for (net.minecraft.world.level.ChunkPos c : WorldGenerator.chunks(box)) {
			LevelChunk chunk = level.getChunk(c.x, c.z);
			boolean[] land = new boolean[16];
			for (int i = 0; i < 16; i++) {
				int x = c.getMinBlockX() + (i & 3) * 4 + 2;
				int z = c.getMinBlockZ() + (i >> 2) * 4 + 2;
				land[i] = x >= box.minX() && x <= box.maxX() && z >= box.minZ() && z <= box.maxZ()
						&& chunk.getFluidState(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z).isEmpty();
			}
			int bottom = QuartPos.fromBlock(box.minY());
			chunk.fillBiomesFromNoise((x, y, z, sampler) -> y >= bottom && land[(z & 3) << 2 | x & 3] ? biome : chunk.getNoiseBiome(x, y, z), level.getChunkSource().randomState().sampler());
			chunk.setUnsaved(true);
			changed.add(chunk);
		}
		level.getChunkSource().chunkMap.resendBiomesForChunks(changed);
	}
}
