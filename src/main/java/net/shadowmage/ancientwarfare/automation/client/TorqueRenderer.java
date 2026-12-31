package net.shadowmage.ancientwarfare.automation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.torque.FlywheelBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.FlywheelControllerBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.HandCrankBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.Machines;
import net.shadowmage.ancientwarfare.automation.torque.SailBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.ShaftBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.SidedBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.StirlingBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.TorqueBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.TorqueTier;
import net.shadowmage.ancientwarfare.automation.torque.WaterWheelBlockEntity;
import net.shadowmage.ancientwarfare.core.api.TorqueTile;

import java.util.HashMap;
import java.util.Map;

/** The turning parts of torque machines. Each part is a model of its own; what stands still belongs to the block. Angles as in 1.12.2. */
public abstract class TorqueRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
	private static final Map<String, ModelResourceLocation> PARTS = new HashMap<>();
	private static final float HALF_PI = (float) Math.PI / 2.0F;

	static {
		for (TorqueTier t : TorqueTier.values()) {
			for (String part : new String[] {"shaft_input", "shaft_output", "shaft_shaft", "shaft_box", "controller_input", "controller_output", "controller_spindle"}) {
				part(part + "_" + t.key());
			}
			for (Direction d : Direction.values()) {
				part("junction_" + d.getName() + "_" + t.key());
				part("distributor_" + d.getName() + "_" + t.key());
			}
			for (String part : new String[] {"extension", "spindle", "upper", "lower", "window", "window_upper", "bars"}) {
				part("flywheel_small_" + part + "_" + t.key());
				part("flywheel_large_" + part + "_" + t.key());
			}
		}
		for (String part : new String[] {"hand_cranked_generator_output", "hand_cranked_generator_input", "waterwheel_generator_wheel", "waterwheel_generator_output", "windmill_generator_output", "stirling_generator_flywheel",
				"stirling_generator_flywheel_arm", "stirling_generator_crank", "stirling_generator_crank2", "stirling_generator_piston_arm", "stirling_generator_piston_arm2", "sail_shaft", "sail_arm", "sail_blade", "sail_joint"}) {
			part(part);
		}
	}

	private static void part(String name) {
		PARTS.put(name, ModelResourceLocation.standalone(AncientWarfareAutomation.id("block/torque/" + name)));
	}

	static void models(ModelEvent.RegisterAdditional event) {
		PARTS.values().forEach(event::register);
	}

	static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(Machines.SHAFT_ENTITY.get(), Shaft::new);
		event.registerBlockEntityRenderer(Machines.SIDED_ENTITY.get(), Sided::new);
		event.registerBlockEntityRenderer(Machines.CONTROLLER_ENTITY.get(), Controller::new);
		event.registerBlockEntityRenderer(Machines.FLYWHEEL_ENTITY.get(), Flywheel::new);
		event.registerBlockEntityRenderer(Machines.HAND_CRANK_ENTITY.get(), HandCrank::new);
		event.registerBlockEntityRenderer(Machines.WATER_WHEEL_ENTITY.get(), WaterWheel::new);
		event.registerBlockEntityRenderer(Machines.WINDMILL_ENTITY.get(), Windmill::new);
		event.registerBlockEntityRenderer(Machines.STIRLING_ENTITY.get(), Stirling::new);
		event.registerBlockEntityRenderer(Machines.SAIL_ENTITY.get(), Sail::new);
		if (AncientWarfareAutomation.CREATE) {
			CreateClient.renderers(event);
		}
	}

	protected TorqueRenderer(BlockEntityRendererProvider.Context context) {}

	/** Draws with the light of the block. */
	protected static final class Pen {
		final PoseStack pose;
		private final MultiBufferSource buffers;
		private final int light;

		Pen(PoseStack pose, MultiBufferSource buffers, int light) {
			this.pose = pose;
			this.buffers = buffers;
			this.light = light;
		}

		void draw(String part) {
			draw(part, 1.0F);
		}

		void draw(String part, float alpha) {
			VertexConsumer to = buffers.getBuffer(alpha < 1.0F ? Sheets.translucentCullBlockSheet() : Sheets.cutoutBlockSheet());
			for (BakedQuad quad : Minecraft.getInstance().getModelManager().getModel(PARTS.get(part)).getQuads(null, null, RandomSource.create(42L), ModelData.EMPTY, null)) {
				to.putBulkData(pose.last(), quad, 1.0F, 1.0F, 1.0F, alpha, light, OverlayTexture.NO_OVERLAY);
			}
		}

		/** Around an axle through that place, in sixteenths of a block. */
		void turn(Axis axis, float angle, float x, float y, float z) {
			pose.rotateAround(axis.rotation(angle), x / 16.0F, y / 16.0F, z / 16.0F);
		}

		void draw(String part, Axis axis, float angle, float x, float y, float z) {
			pose.pushPose();
			turn(axis, angle, x, y, z);
			draw(part);
			pose.popPose();
		}

		/** The models look north. */
		void face(Direction d) {
			if (d.getAxis() == Direction.Axis.Y) {
				turn(Axis.XP, HALF_PI * d.getStepY(), 8, 8, 8);
			} else {
				pose.rotateAround(Axis.YP.rotationDegrees(180.0F - d.toYRot()), 0.5F, 0.5F, 0.5F);
			}
		}
	}

	protected abstract void draw(T be, float partial, Pen pen);

	@Override
	public final void render(T be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		pose.pushPose();
		draw(be, partial, new Pen(pose, buffers, light));
		pose.popPose();
	}

	@Override
	public int getViewDistance() {
		return 128;
	}

	/** The axle at the back turns with the neighbour that drives it. */
	private static float driven(TorqueBlockEntity be, float partial, float own) {
		TorqueTile by = be.drivenBy(be.facing().getOpposite());
		return by == null ? own : by.turned(be.facing(), partial);
	}

	private static String tier(BlockEntity be) {
		String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath();
		return path.substring(path.lastIndexOf('_'));
	}

	private static final class Shaft extends TorqueRenderer<ShaftBlockEntity> {
		Shaft(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(ShaftBlockEntity be, float partial, Pen pen) {
			String tier = tier(be);
			float angle = be.turned(be.facing(), partial);
			boolean first = be.previous() == null;
			pen.face(be.facing());
			if (first) {
				pen.draw("shaft_box" + tier);
				pen.draw("shaft_input" + tier, Axis.ZP, driven(be, partial, angle), 8, 8, 8);
			}
			pen.turn(Axis.ZP, angle, 8, 8, 8);
			pen.draw("shaft_shaft" + tier);
			if (be.next() == null) {
				pen.draw("shaft_output" + tier);
			}
		}
	}

	private static final class Sided extends TorqueRenderer<SidedBlockEntity> {
		Sided(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(SidedBlockEntity be, float partial, Pen pen) {
			String tier = tier(be);
			String kind = be.getBlockState().is(Machines.JUNCTIONS.get(TorqueTier.LIGHT)) || be.getBlockState().is(Machines.JUNCTIONS.get(TorqueTier.MEDIUM)) || be.getBlockState().is(Machines.JUNCTIONS.get(TorqueTier.HEAVY)) ? "junction_" : "distributor_";
			for (Direction d : Direction.values()) {
				if ((be.connected() & 1 << d.ordinal()) != 0) {
					TorqueTile by = be.givesTorque(d) ? null : be.drivenBy(d);
					float angle = by == null ? be.turned(d, partial) : -by.turned(d.getOpposite(), partial);
					Axis axis = switch (d.getAxis()) {
						case X -> Axis.XP;
						case Y -> Axis.YP;
						case Z -> Axis.ZP;
					};
					pen.draw(kind + d.getName() + tier, axis, d.ordinal() % 2 == 0 ? angle : -angle, 8, 8, 8);
				}
			}
		}
	}

	private static final class Controller extends TorqueRenderer<FlywheelControllerBlockEntity> {
		Controller(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(FlywheelControllerBlockEntity be, float partial, Pen pen) {
			String tier = tier(be);
			float angle = be.turned(be.facing(), partial);
			FlywheelBlockEntity wheel = be.flywheel();
			pen.face(be.facing());
			pen.draw("controller_output" + tier, Axis.ZP, angle, 8, 8, 8);
			pen.draw("controller_input" + tier, Axis.ZP, driven(be, partial, angle), 8, 8, 8);
			pen.draw("controller_spindle" + tier, Axis.YP, wheel == null ? 0.0F : wheel.turned(partial), 8, 8, 8);
		}
	}

	private static final class Flywheel extends TorqueRenderer<FlywheelBlockEntity> {
		Flywheel(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(FlywheelBlockEntity be, float partial, Pen pen) {
			if (be.whole() != null && !be.isMiddle()) {
				return;
			}
			String size = be.width() > 1 ? "flywheel_large_" : "flywheel_small_", tier = tier(be);
			for (int i = 0; i < be.height(); i++) {
				boolean top = i == be.height() - 1;
				pen.pose.pushPose();
				pen.pose.translate(0.0F, i, 0.0F);
				pen.draw(size + "bars" + tier);
				if (i == 0) {
					pen.draw(size + "lower" + tier);
				}
				if (top) {
					pen.draw(size + "upper" + tier);
				}
				pen.pose.pushPose();
				pen.turn(Axis.YP, be.turned(partial), 8, 8, 8);
				pen.draw(size + "spindle" + tier);
				if (!top) {
					pen.draw(size + "extension" + tier);
				}
				pen.pose.popPose();
				pen.draw(size + "window" + tier, 0.25F);
				if (!top) {
					pen.draw(size + "window_upper" + tier, 0.25F);
				}
				pen.pose.popPose();
			}
		}

		@Override
		public AABB getRenderBoundingBox(FlywheelBlockEntity be) {
			BlockPos p = be.getBlockPos();
			return new AABB(p).inflate(1.0D, 0.0D, 1.0D).expandTowards(0.0D, be.height(), 0.0D);
		}
	}

	/** Between a shaft of Create and ours. Both ends are one axle. */
	static class Coupling<T extends BlockEntity & TorqueTile> extends TorqueRenderer<T> {
		private final java.util.function.Function<T, Direction> front;

		Coupling(BlockEntityRendererProvider.Context context, java.util.function.Function<T, Direction> front) {
			super(context);
			this.front = front;
		}

		@Override
		protected void draw(T be, float partial, Pen pen) {
			Direction d = front.apply(be);
			pen.face(d);
			pen.turn(Axis.ZP, be.turned(d, partial), 8, 8, 8);
			pen.draw("junction_north_medium");
			pen.draw("junction_south_medium");
		}
	}

	private static final class HandCrank extends TorqueRenderer<HandCrankBlockEntity> {
		HandCrank(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(HandCrankBlockEntity be, float partial, Pen pen) {
			pen.face(be.facing());
			pen.draw("hand_cranked_generator_output", Axis.ZP, be.turned(be.facing(), partial), 8, 8, 8);
			pen.draw("hand_cranked_generator_input", Axis.YP, be.cranked(partial), 8, 10.5F, 11.5F);
		}
	}

	private static final class WaterWheel extends TorqueRenderer<WaterWheelBlockEntity> {
		WaterWheel(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(WaterWheelBlockEntity be, float partial, Pen pen) {
			pen.face(be.facing());
			pen.draw("waterwheel_generator_output", Axis.ZP, be.turned(be.facing(), partial), 8, 8, 8);
			if (be.runs()) {
				pen.draw("waterwheel_generator_wheel", Axis.ZP, be.wheel(partial), 8, 8, 16);
			}
		}

		@Override
		public AABB getRenderBoundingBox(WaterWheelBlockEntity be) {
			return new AABB(be.getBlockPos()).inflate(1.0D);
		}
	}

	private static final class Windmill extends TorqueRenderer<net.shadowmage.ancientwarfare.automation.torque.WindmillBlockEntity> {
		Windmill(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(net.shadowmage.ancientwarfare.automation.torque.WindmillBlockEntity be, float partial, Pen pen) {
			pen.face(be.facing());
			pen.draw("windmill_generator_output", Axis.ZP, be.turned(be.facing(), partial), 8, 8, 8);
		}
	}

	private static final class Stirling extends TorqueRenderer<StirlingBlockEntity> {
		Stirling(BlockEntityRendererProvider.Context context) {super(context);}

		/** The angle of a rod between a crank and a piston that is a little to the side. */
		private static float rod(float crank, float length, float aside) {
			double x = Math.sin(crank);
			return (float) Math.atan2(aside - x, Math.sqrt(length * length - x * x));
		}

		@Override
		protected void draw(StirlingBlockEntity be, float partial, Pen pen) {
			float angle = be.turned(be.facing(), partial);
			pen.face(be.facing());
			pen.pose.pushPose();
			pen.turn(Axis.ZP, angle, 8, 8, 0);
			pen.draw("stirling_generator_flywheel");
			pen.draw("stirling_generator_flywheel_arm", Axis.ZP, -angle, 9, 8, 7.5F);
			pen.pose.popPose();
			pen.draw("stirling_generator_crank2", Axis.ZP, angle, 12, 11, 0);
			pen.turn(Axis.ZP, -angle, 12, 12, 0);
			pen.draw("stirling_generator_crank");
			pen.draw("stirling_generator_piston_arm", Axis.ZP, angle + rod(-angle, 9.0F, 0.0F), 11, 12, 0);
			pen.draw("stirling_generator_piston_arm2", Axis.ZP, angle + rod(-angle - HALF_PI, 7.0F, -2.0F), 11, 12, 0);
		}
	}

	private static final class Sail extends TorqueRenderer<SailBlockEntity> {
		Sail(BlockEntityRendererProvider.Context context) {super(context);}

		@Override
		protected void draw(SailBlockEntity be, float partial, Pen pen) {
			if (!be.isMiddle()) {
				return;
			}
			int length = (be.height() - 1) / 2;
			pen.face(be.direction());
			pen.turn(Axis.ZP, be.turned(partial), 8, 8, 8);
			pen.draw("sail_shaft");
			for (int i = 0; i < 4; i++) {
				pen.pose.pushPose();
				pen.turn(Axis.ZP, i * HALF_PI, 8, 8, 8);
				if (i < 2) {
					pen.draw("sail_arm");
				}
				for (int k = 1; k < length; k++) {
					pen.draw("sail_blade");
					if (k == length - 1) {
						pen.draw("sail_joint");
					} else {
						pen.pose.translate(0.0F, 1.0F, 0.0F);
					}
				}
				pen.pose.popPose();
			}
		}

		@Override
		public AABB getRenderBoundingBox(SailBlockEntity be) {
			return new AABB(be.getBlockPos()).inflate(be.isMiddle() ? be.height() / 2.0D + 1.0D : 0.0D);
		}

		@Override
		public boolean shouldRenderOffScreen(SailBlockEntity be) {
			return be.isMiddle();
		}

		@Override
		public int getViewDistance() {
			return 256;
		}
	}
}
