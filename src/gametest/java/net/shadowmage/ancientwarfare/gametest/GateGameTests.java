package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateProxyBlock;
import net.shadowmage.ancientwarfare.structure.gate.GateType;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import java.util.List;

@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class GateGameTests {
	private static final String WIDE = "gametest/wide";

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static GateEntity gate(GameTestHelper h, GateType type, BlockPos a, BlockPos b, Direction look) {
		GateEntity gate = GateEntity.create(h.getLevel(), type, h.absolutePos(a), h.absolutePos(b), look);
		h.getLevel().addFreshEntity(gate);
		return gate;
	}

	private static boolean solid(GameTestHelper h, BlockPos pos) {
		return h.getBlockState(pos).is(AWStructureRegistries.GATE_PROXY.get()) && !h.getBlockState(pos).getCollisionShape(h.getLevel(), h.absolutePos(pos)).isEmpty();
	}

	@GameTest(template = WIDE, timeoutTicks = 400)
	public static void gatesBlockOpenAndBreak(GameTestHelper h) {
		BlockPos low = new BlockPos(2, 2, 4);
		BlockPos middle = new BlockPos(3, 2, 4);
		GateEntity gate = gate(h, GateType.VERTICAL_WOODEN, low, new BlockPos(4, 4, 4), Direction.SOUTH);
		h.runAfterDelay(5, () -> {
			check(solid(h, middle) && solid(h, low.above(2)), "a closed gate lets everything through");
			h.useBlock(middle, h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE)); // creative
		});
		h.runAfterDelay(10, () -> check(gate.isOpen() && !solid(h, middle), "still solid while opening"));
		h.runAfterDelay(140, () -> {
			check(gate.edge(1) == 3.0F, "edge " + gate.edge(1));
			CompoundTag saved = new CompoundTag();
			gate.save(saved);
			h.setBlock(low.below().west(), Blocks.REDSTONE_BLOCK);
			h.setBlock(low.west(), Blocks.REDSTONE_BLOCK); // closes it
			var copy = EntityType.create(saved, h.getLevel()).orElseThrow();
			check(((GateEntity) copy).isOpen() && ((GateEntity) copy).opening().equals(gate.opening()), "an open gate was not saved as it was");
		});
		h.runAfterDelay(280, () -> {
			check(!gate.isOpen() && solid(h, middle), "redstone did not close it: " + gate.edge(1));
			var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 7));
			zombie.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY); // some mods arm every zombie
			check(gate.hurt(h.getLevel().damageSources().mobAttack(zombie), 20) && gate.health() == 60, "health " + gate.health());
			check(!gate.hurt(h.getLevel().damageSources().fall(), 20), "hurt by falling");
			gate.hurt(h.getLevel().damageSources().explosion(null, null), 10);
			check(gate.isRemoved(), "an explosion of 100 leaves it at " + gate.health());
			h.assertBlockPresent(Blocks.AIR, middle);
			h.succeed();
		});
	}

	@GameTest(template = WIDE, timeoutTicks = 260)
	public static void drawbridgeCanBeWalkedOn(GameTestHelper h) {
		BlockPos low = new BlockPos(2, 2, 2);
		GateEntity bridge = gate(h, GateType.DRAWBRIDGE, low, new BlockPos(4, 6, 2), Direction.SOUTH);
		h.runAfterDelay(5, bridge::toggle);
		h.runAfterDelay(110, () -> {
			for (int z = 0; z < 5; z++) {
				check(h.getBlockState(low.offset(1, 0, z)).is(AWStructureRegistries.GATE_PROXY.get()) && h.getBlockState(low.offset(1, 0, z)).getValue(GateProxyBlock.AXIS) == Direction.Axis.Y && solid(h, low.offset(1, 0, z)), "no deck at " + z);
			}
			check(!solid(h, low.offset(1, 2, 0)), "the way in is blocked");
			bridge.toggle();
		});
		h.runAfterDelay(115, () -> h.assertBlockPresent(Blocks.AIR, low.offset(1, 0, 3)));
		h.runAfterDelay(215, () -> {
			check(!bridge.isOpen() && solid(h, low.offset(1, 2, 0)), "not raised again");
			h.setBlock(low.offset(1, 0, 3), Blocks.STONE);
			bridge.toggle();
			check(!bridge.isOpen(), "lowered onto a stone");
			bridge.discard();
			h.succeed();
		});
	}

	/** Turned and mirrored buildings must have the gate exactly where its opening ends up. */
	@GameTest(template = WIDE)
	public static void gatesTurnWithTheirBuilding(GameTestHelper h) {
		BlockPos first = new BlockPos(1, 0, 3);
		BlockPos second = new BlockPos(4, 2, 3);
		BuildingDefinition building = BuildingDefinition.bare(ResourceLocation.fromNamespaceAndPath("awtest", "gatehouse"));
		TemplateBuilder b = new TemplateBuilder(new Vec3i(6, 3, 5));
		b.block(BlockPos.ZERO, net.minecraft.nbt.NbtUtils.writeBlockState(Blocks.STONE.defaultBlockState()), null);
		CompoundTag data = new CompoundTag();
		data.putString("id", "ancientwarfarestructure:aw_gate");
		data.putString("gate", "drawbridge");
		Vec3 middle = new Vec3(3, 0, 3.5D);
		data.put("a", GateEntity.list(Vec3.atCenterOf(first).subtract(middle)));
		data.put("b", GateEntity.list(Vec3.atCenterOf(second).subtract(middle)));
		data.putString("facing", "south");
		data.putString("faction", "empire");
		b.entity(middle.x, middle.y, middle.z, data);
		ServerLevel level = h.getLevel();
		BuildingResolver.Resolved resolved = BuildingResolver.resolve(building, b.build(), ReplacementContext.NONE);
		check(resolved.report().missing().isEmpty(), "gates are missing: " + resolved.report().lines());
		for (Rotation rotation : Rotation.values()) {
			for (Mirror mirror : Mirror.values()) {
				Spot spot = new Spot(h.absolutePos(new BlockPos(5, 2, 5)), rotation, mirror);
				BoundingBox box = BuildingPlacer.box(building, resolved.size(), spot);
				BuildingPlacer.place(level, resolved, spot, null);
				List<GateEntity> gates = level.getEntitiesOfClass(GateEntity.class, AABB.of(box));
				check(gates.size() == 1, gates.size() + " gates, " + rotation + " " + mirror);
				BlockPos origin = BuildingPlacer.origin(building, resolved.size(), spot);
				BoundingBox wanted = BoundingBox.fromCorners(StructureTemplate.calculateRelativePosition(BuildingPlacer.settings(spot), first).offset(origin), StructureTemplate.calculateRelativePosition(BuildingPlacer.settings(spot), second).offset(origin));
				GateEntity gate = gates.get(0);
				check(gate.opening().equals(wanted), rotation + " " + mirror + ": " + gate.opening() + " instead of " + wanted);
				check(gate.facing() == rotation.rotate(mirror.mirror(Direction.SOUTH)), rotation + " " + mirror + ": opens " + gate.facing());
				gate.discard();
				BlockPos.betweenClosedStream(box).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
			}
		}
		h.succeed();
	}

	@GameTest(template = WIDE, timeoutTicks = 300)
	public static void factionGatesKnowTheirFriends(GameTestHelper h) {
		GateEntity gate = gate(h, GateType.SINGLE_IRON, new BlockPos(3, 2, 5), new BlockPos(5, 3, 5), Direction.SOUTH);
		CompoundTag tag = new CompoundTag();
		gate.saveWithoutId(tag);
		tag.putString("faction", "empire");
		gate.load(tag);
		Player player = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "gatetest"));
		Standings standings = Standings.of(h.getLevel().getServer());
		standings.set(player.getUUID(), "empire", -10);
		check(!gate.mayUse(player), "opens for an enemy");
		standings.set(player.getUUID(), "empire", 10);
		check(gate.mayUse(player), "closed to a friend");
		BlockPos.betweenClosed(new BlockPos(1, 1, 1), new BlockPos(8, 1, 8)).forEach(p -> h.setBlock(p, Blocks.STONE));
		CompoundTag npc = new CompoundTag();
		npc.putString("id", "ancientwarfarenpc:faction.soldier");
		npc.putString("factionName", "empire");
		FactionNpc soldier = (FactionNpc) EntityType.create(npc, h.getLevel()).orElseThrow();
		soldier.moveTo(h.absoluteVec(new Vec3(4.5D, 2, 7.5D)));
		h.getLevel().addFreshEntity(soldier);
		boolean[] opened = {false};
		h.onEachTick(() -> {
			opened[0] |= gate.isOpen();
			if (!opened[0]) {
				Vec3 to = h.absoluteVec(new Vec3(h.getTick() / 40 % 2 == 0 ? 2.5D : 6.5D, 2, 7.0D));
				soldier.getNavigation().moveTo(to.x, to.y, to.z, 1.0D);
			} else if (!soldier.isRemoved()) {
				soldier.discard();
			}
		});
		h.succeedWhen(() -> check(opened[0] && !gate.isOpen() && h.getTick() > 20, "opened: " + opened[0] + ", edge " + gate.edge(1)));
	}
}
