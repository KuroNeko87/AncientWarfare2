package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Control blocks in loaded chunks, so that a new block finds its warehouse without a search. Server thread only. */
final class Warehouses {
	private static final Map<Level, Set<WarehouseBlockEntity>> LOADED = new WeakHashMap<>();

	private Warehouses() {}

	static void add(WarehouseBlockEntity warehouse) {
		LOADED.computeIfAbsent(warehouse.getLevel(), l -> new HashSet<>()).add(warehouse);
		LOADED.get(warehouse.getLevel()).forEach(WarehouseBlockEntity::lookAgain);
	}

	static void remove(WarehouseBlockEntity warehouse) {
		Set<WarehouseBlockEntity> there = LOADED.get(warehouse.getLevel());
		if (there != null && there.remove(warehouse)) {
			there.forEach(WarehouseBlockEntity::lookAgain);
		}
	}

	/** Which of several warehouses that part belongs to: always the same one, as long as nothing is built or taken away. */
	@Nullable
	static WarehouseBlockEntity of(PartBlockEntity part) {
		return LOADED.getOrDefault(part.getLevel(), Set.of()).stream().filter(w -> !w.isRemoved() && w.reaches(part)).min(Comparator.comparing(WarehouseBlockEntity::getBlockPos)).orElse(null);
	}

	static void lookAgain(PartBlockEntity part) {
		if (part.getLevel() != null && !part.getLevel().isClientSide) {
			LOADED.getOrDefault(part.getLevel(), Set.of()).forEach(w -> {
				if (w.isNear(part.getBlockPos())) {
					w.lookAgain();
				}
			});
		}
	}
}
