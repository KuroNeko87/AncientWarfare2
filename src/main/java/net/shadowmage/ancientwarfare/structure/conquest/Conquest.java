package net.shadowmage.ancientwarfare.structure.conquest;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.structure.block.FlagBlockEntity;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;
import net.shadowmage.ancientwarfare.structure.encounter.SpawnerScheduler;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import java.util.ArrayList;
import java.util.List;

/** Claiming a building at its flag once its defenders are beaten. */
public final class Conquest {
	/** What still stands in the way. {@code loaded} is false if part of the building is not loaded, and then nothing is certain. */
	public record Defence(boolean loaded, int resistance, List<LivingEntity> creatures, List<AdvancedSpawnerBlockEntity> spawners) {
		public boolean beaten() {
			return loaded && resistance < AWStructureConfig.CONQUEST_THRESHOLD.get();
		}
	}

	private Conquest() {}

	public static Defence defence(ServerLevel level, BoundingBox box) {
		List<LivingEntity> creatures = new ArrayList<>();
		List<AdvancedSpawnerBlockEntity> spawners = new ArrayList<>();
		for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
			for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
				if (!level.hasChunk(x, z) || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) { // creatures come a little after their chunk
					return new Defence(false, Integer.MAX_VALUE, creatures, spawners);
				}
			}
		}
		int resistance = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.of(box), e -> e.isAlive() && e.getPersistentData().contains(EncounterMobs.TAG))) {
			int worth = EncounterMobs.mark(e).getInt("resistance");
			if (worth > 0 && !EncounterMobs.mark(e).getBoolean("peaceful")) {
				creatures.add(e);
				resistance += worth;
			}
		}
		for (AdvancedSpawnerBlockEntity spawner : SpawnerScheduler.inside(level, box)) {
			Encounter e = spawner.encounter();
			int worth = e == null ? 0 : e.conquest().resistance() < 0 ? AWStructureConfig.SPAWNER_RESISTANCE.get() : e.conquest().resistance();
			if (worth > 0 && spawner.fights()) {
				spawners.add(spawner);
				resistance += worth;
			}
		}
		return new Defence(true, resistance, creatures, spawners);
	}

	public static void claim(ServerLevel level, BlockPos pos, FlagBlockEntity flag, ServerPlayer player) {
		StructureRecords records = StructureRecords.of(level);
		StructureRecords.Entry entry = records.at(pos);
		if (flag.owner() != null) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.owned_by", flag.ownerName()), true);
			return;
		}
		if (entry == null || !player.mayBuild()) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.no_building_here"), true);
			return;
		}
		Defence defence = defence(level, entry.box);
		if (!defence.loaded) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.not_loaded"), true);
			return;
		}
		if (!defence.beaten()) {
			defence.creatures.forEach(e -> e.addEffect(new MobEffectInstance(MobEffects.GLOWING, Math.max(1, AWStructureConfig.HIGHLIGHT.get()))));
			defence.spawners.forEach(s -> level.sendParticles(player, ParticleTypes.FLAME, true, s.getBlockPos().getX() + 0.5D, s.getBlockPos().getY() + 1.2D, s.getBlockPos().getZ() + 0.5D, 30, 0.3D, 0.5D, 0.3D, 0.01D));
			player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.defended", defence.creatures.size(), defence.spawners.size(), defence.resistance,
					AWStructureConfig.CONQUEST_THRESHOLD.get()).withStyle(ChatFormatting.RED), true);
			if (!defence.creatures.isEmpty() || !defence.spawners.isEmpty()) {
				BlockPos near = defence.creatures.isEmpty() ? defence.spawners.get(0).getBlockPos() : defence.creatures.get(0).blockPosition();
				player.sendSystemMessage(Component.translatable("message.ancientwarfarestructure.defender_at", near.toShortString()));
			}
			return;
		}
		defence.creatures.forEach(EncounterMobs::remove);
		defence.spawners.forEach(s -> {
			if (s.encounter() != null && s.encounter().conquest().endsWhenConquered()) {
				level.removeBlock(s.getBlockPos(), false);
			}
		});
		quiet(level, entry.box);
		records.claim(entry, player.getUUID(), player.getGameProfile().getName());
		flag.setOwner(player);
		level.playSound(null, pos, AWStructureRegistries.PROTECTION_FLAG_CLAIM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
		player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.claimed"), true);
	}

	/** Alarm bells and war drums stop when their building is taken. */
	private static void quiet(ServerLevel level, BoundingBox box) {
		for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
			for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
				List.copyOf(level.getChunk(x, z).getBlockEntities().values()).forEach(be -> {
					if (be instanceof SoundBlockEntity sound && box.isInside(be.getBlockPos())) {
						sound.conquered();
					}
				});
			}
		}
	}
}
