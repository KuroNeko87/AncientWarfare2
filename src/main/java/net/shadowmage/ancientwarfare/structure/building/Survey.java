package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.TreeMap;

/** Everything there is to know about a building before it is started, read one piece at a time so that size does not matter. */
public record Survey(BuildingDefinition building, Vec3i size, PlacementReport report, Materials materials) {
	public static Survey of(ServerLevel level, BuildingDefinition building, BlockPos entrance) throws IOException {
		PlacementReport report = new PlacementReport();
		Materials materials = new Materials(new LinkedHashMap<>(), new TreeMap<>());
		ReplacementContext context = ReplacementContext.of(level, entrance, building.id(), building.category(), building.faction(), building.tier());
		for (int i = 0; i < Buildings.pieceCount(building); i++) {
			BuildingResolver.Resolved piece = BuildingResolver.resolve(building, Buildings.piece(level.getServer(), building, i).raw(), context);
			report.addAll(piece.report());
			materials.add(piece.nbt(), level.registryAccess());
		}
		return new Survey(building, Buildings.fullSize(level.getServer(), building), report, materials.sorted());
	}

	@Nullable
	public String refusal() {
		return BuildingResolver.refusal(report);
	}
}
