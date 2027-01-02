package net.shadowmage.ancientwarfare.vehicle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Kind;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Weapon;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.shadowmage.ancientwarfare.vehicle.item.VehicleItem;

class VehicleRenderer extends EntityRenderer<Vehicle> {
	VehicleRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.0F;
		VehicleLooks.load(context.getResourceManager()); // renderers are made anew whenever resources are loaded
	}

	@Override
	public void render(Vehicle vehicle, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		Kind kind = vehicle.kind();
		VehicleLooks.Look look = VehicleLooks.get(kind.looks());
		if (look != null) {
			float turned = Mth.rotLerp(partial, vehicle.yRotO, vehicle.getYRot());
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(180.0F - turned));
			pose.scale(-look.scale(), -look.scale(), look.scale());
			move(look, vehicle, kind, partial);
			boolean faint = !AWVehicleConfig.FIRST_PERSON.get() && vehicle.driver() == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
			ResourceLocation texture = look.texture(vehicle.materialLevel());
			float hurt = 1.0F - vehicle.hurtTime();
			look.root().render(pose, buffers.getBuffer(faint ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(faint ? 0.2F : 1.0F, 1.0F, hurt, hurt));
			pose.popPose();
		}
		super.render(vehicle, yaw, partial, pose, buffers, light);
	}

	/** The parts that move have the same names in all models of 1.12.2. */
	private static void move(VehicleLooks.Look look, Vehicle vehicle, Kind kind, float partial) {
		float wheels = vehicle.wheels(partial);
		for (String wheel : new String[] {"FRWheelPivot", "FLWheelPivot", "RRWheelPivot", "RLWheelPivot", "padleAxle"}) {
			look.turn(wheel, wheels);
		}
		boolean moving = Math.abs(vehicle.motion()) > 0.02F;
		for (String hitch : new String[] {"cartHitchLeft", "cartHitchRight", "cartHitchFront"}) {
			look.turn(hitch, moving ? 0 : 25);
		}
		Weapon weapon = kind.weapon();
		if (weapon == null) {
			return;
		}
		Vehicle.Moving m = vehicle.moving(partial);
		switch (weapon.mechanism()) {
			case CATAPULT -> {
				look.turnAside("turretMidBeam", m.turret());
				look.turn("armMain", m.arm());
				look.turn("pulleyAxle", m.crank());
			}
			case BALLISTA -> {
				look.turnAside("armMain", m.turret());
				look.turn("armMain", -m.pitch());
				look.turn("crankAxle", m.crank());
				look.turnAside("armLeftMain", -m.arm());
				look.turnAside("armRightMain", m.arm());
				look.turnAside("stringLeft", -m.string());
				look.turnAside("stringRight", m.string());
				look.turn("trigger1", m.trigger());
			}
			case TREBUCHET -> {
				look.turnAside("turretMidBeam", m.turret());
				look.turn("trebuchetAxle", m.arm());
				look.turn("trebuchetWeightAxle", -m.arm());
				look.turn("trebuchetSlingString", m.string());
			}
			case CANNON -> {
				if (weapon.turret() > 0) {
					look.turnAside("cannonBaseMid", m.turret() + 180);
				}
				look.turn("axleRight", m.pitch());
			}
			case RAM -> {
				for (String rope : new String[] {"ramRopeFL", "ramRopeFR", "ramRopeRR", "ramRopeRL"}) {
					look.turn(rope, m.arm());
				}
				look.turn("ramLog", -m.arm());
			}
			case ROCKETS -> look.turn("frontAxle", moving ? -8 : -weapon.pitchMax());
		}
	}

	@Override
	protected boolean shouldShowName(Vehicle vehicle) {
		return super.shouldShowName(vehicle) || AWVehicleConfig.NAMEPLATES.get() && !vehicle.hasPassenger(Minecraft.getInstance().player) && Minecraft.renderNames();
	}

	@Override
	protected void renderNameTag(Vehicle vehicle, Component name, PoseStack pose, MultiBufferSource buffers, int light, float partial) {
		if (AWVehicleConfig.NAMEPLATE_HEALTH.get()) {
			float most = vehicle.kind().health() * vehicle.kind().level(vehicle.materialLevel()).health();
			name = name.copy().append(" " + VehicleItem.number(vehicle.health()) + "/" + VehicleItem.number(most));
		}
		super.renderNameTag(vehicle, name, pose, buffers, light, partial);
	}

	/** Arms and hitches reach farther than what one runs into. */
	@Override
	public boolean shouldRender(Vehicle vehicle, Frustum frustum, double x, double y, double z) {
		return vehicle.shouldRender(x, y, z) && frustum.isVisible(vehicle.getBoundingBox().inflate(vehicle.getBbWidth(), vehicle.getBbHeight() * 2, vehicle.getBbWidth()));
	}

	@Override
	public ResourceLocation getTextureLocation(Vehicle vehicle) {
		VehicleLooks.Look look = VehicleLooks.get(vehicle.kind().looks());
		return look == null ? MissingTextureAtlasSprite.getLocation() : look.texture(vehicle.materialLevel());
	}
}
