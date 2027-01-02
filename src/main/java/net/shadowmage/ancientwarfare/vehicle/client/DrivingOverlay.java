package net.shadowmage.ancientwarfare.vehicle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.Ammunition;
import net.shadowmage.ancientwarfare.vehicle.data.Ballistics;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Mechanism;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Weapon;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.shadowmage.ancientwarfare.vehicle.item.VehicleItem;

import java.util.ArrayList;
import java.util.List;

/** What the driver sees: numbers in the corner, and the way the shot will take. */
final class DrivingOverlay {
	private DrivingOverlay() {}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarevehicle.overlay." + key, args);
	}

	private static String n(double value) {
		return VehicleItem.number(Math.round(value * 10) / 10.0F);
	}

	static void numbers(GuiGraphics graphics) {
		Minecraft mc = Minecraft.getInstance();
		Vehicle v = VehicleKeys.driven();
		if (v == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || !AWVehicleConfig.OVERLAY.get()) {
			return;
		}
		boolean more = AWVehicleConfig.ADVANCED_OVERLAY.get();
		List<Component> lines = new ArrayList<>();
		Weapon w = v.kind().weapon();
		boolean empty = false;
		if (w != null && w.mechanism() != Mechanism.RAM) {
			ResourceLocation loaded = v.armament.selected();
			empty = loaded == null || v.ammunitionCount() == 0;
			lines.add(loaded == null ? text("empty") : text("ammunition", BuiltInRegistries.ITEM.get(loaded).getDescription(), v.ammunitionCount()));
			if (VehicleKeys.target != null) {
				lines.add(text("range", n(VehicleKeys.target.subtract(v.armament.muzzle()).horizontalDistance())));
			}
			lines.add(text("pitch", n(v.pitch())));
			if (w.turret() > 0) {
				lines.add(text("turret", n(v.turret())));
			}
			lines.add(text("power", n(v.armament.launchSpeed()), n(v.armament.mostPower())));
		}
		if (more && v.stats().speed() > 0) {
			lines.add(text("speed", n(Math.abs(v.motion()) * 20), n(v.stats().speed() * v.stats().drag() * 20)));
		}
		for (int i = 0; i < lines.size(); i++) {
			graphics.drawString(mc.font, lines.get(i), 10, 10 + i * 10, i == 0 && empty ? 0xFF5555 : 0xFFFFFF);
		}
	}

	static void flight(RenderLevelStageEvent event) {
		Vehicle v = VehicleKeys.driven();
		Weapon w = v == null ? null : v.kind().weapon();
		if (w == null || !AWVehicleConfig.ADVANCED_OVERLAY.get() || Minecraft.getInstance().options.hideGui) {
			return;
		}
		PoseStack pose = event.getPoseStack();
		Vec3 camera = event.getCamera().getPosition();
		MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
		VertexConsumer lines = buffers.getBuffer(RenderType.lines());
		pose.pushPose();
		pose.translate(-camera.x, -camera.y, -camera.z);
		Vec3 now = v.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false));
		float yaw = v.getYRot() * Mth.DEG_TO_RAD;
		line(pose, lines, now.add(0, 0.12D, 0), now.add(-Mth.sin(yaw) * 20, 0.12D, Mth.cos(yaw) * 20), 1, 1, 1);
		if (w.mechanism() == Mechanism.RAM) {
			BlockPos hit = v.armament.rammed().getFirst();
			for (AABB box : List.of(new AABB(hit).inflate(1, 0, 0), new AABB(hit).inflate(0, 1, 0), new AABB(hit).inflate(0, 0, 1))) {
				LevelRenderer.renderLineBox(pose, lines, box, 1, 0.2F, 0.2F, 1);
			}
		} else {
			ResourceLocation loaded = v.armament.selected();
			Ammunition kind = loaded == null ? null : Vehicles.AMMUNITION.get(loaded);
			Vec3 at = v.armament.muzzle().add(now.subtract(v.position()));
			float pitch = v.pitch() * Mth.DEG_TO_RAD;
			float way = (v.getYRot() + v.turret()) * Mth.DEG_TO_RAD;
			Vec3 to = new Vec3(-Mth.sin(way) * Mth.cos(pitch), Mth.sin(pitch), Mth.cos(way) * Mth.cos(pitch));
			boolean rocket = kind != null && kind.rocket();
			Vec3 speed = to.scale(rocket ? Ballistics.THRUST : v.armament.launchSpeed() * 0.05D);
			int burn = rocket ? (int) (v.armament.launchSpeed() * Ballistics.BURNING) : 0;
			for (int i = 0; i < 1000 && at.y >= v.getY(); i++) {
				Vec3 next = at.add(speed);
				line(pose, lines, at, next, 1, 0.4F, 0.4F);
				at = next;
				speed = burn-- > 0 ? speed.add(to.scale(Ballistics.THRUST)) : speed.add(0, -Ballistics.GRAVITY, 0);
			}
		}
		pose.popPose();
		buffers.endBatch(RenderType.lines());
	}

	private static void line(PoseStack pose, VertexConsumer out, Vec3 a, Vec3 b, float red, float green, float blue) {
		Vec3 n = b.subtract(a).normalize();
		out.addVertex(pose.last(), (float) a.x, (float) a.y, (float) a.z).setColor(red, green, blue, 0.6F).setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
		out.addVertex(pose.last(), (float) b.x, (float) b.y, (float) b.z).setColor(red, green, blue, 0.6F).setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
	}
}
