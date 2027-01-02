package net.shadowmage.ancientwarfare.vehicle.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;

import java.util.List;
import java.util.Locale;

/** Any vehicle, packed up. */
public class VehicleItem extends Item {
	public VehicleItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		VehicleData data = stack.get(AncientWarfareVehicle.DATA.get());
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
		if (data == null || hit.getType() != HitResult.Type.BLOCK) {
			return InteractionResultHolder.pass(stack);
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResultHolder.sidedSuccess(stack, true);
		}
		if (Vehicles.KINDS.get(data.kind()) == null) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarevehicle.unknown", data.kind().toString()), true);
			return InteractionResultHolder.fail(stack);
		}
		if (!level.mayInteract(player, hit.getBlockPos()) || !player.mayUseItemAt(hit.getBlockPos(), hit.getDirection(), stack) || !Access.allows(server, hit.getBlockPos(), Owner.of(player), Access.Action.CHANGE)) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarevehicle.protected"), true);
			return InteractionResultHolder.fail(stack);
		}
		Vehicle vehicle = Vehicle.create(level, data);
		Vec3 at = hit.getLocation();
		if (hit.getDirection().getAxis().isHorizontal()) {
			Direction out = hit.getDirection();
			at = at.add(out.getStepX() * vehicle.getBbWidth() / 2, 0, out.getStepZ() * vehicle.getBbWidth() / 2);
		}
		vehicle.moveTo(at.x, at.y, at.z, player.getYRot(), 0);
		if (AWVehicleConfig.SETUP_TIME.get()) {
			vehicle.setUp(AWVehicleConfig.SETUP_TICKS.get());
		}
		if (!level.addFreshEntity(vehicle)) {
			return InteractionResultHolder.fail(stack);
		}
		level.gameEvent(player, GameEvent.ENTITY_PLACE, at);
		stack.consume(1, player);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public Component getName(ItemStack stack) {
		VehicleData data = stack.get(AncientWarfareVehicle.DATA.get());
		return data == null ? super.getName(stack) : AncientWarfareVehicle.name(data.kind());
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		VehicleData data = stack.get(AncientWarfareVehicle.DATA.get());
		Vehicles.Kind kind = data == null ? null : Vehicles.KINDS.get(data.kind());
		if (kind == null) {
			return;
		}
		lines.add(AncientWarfareVehicle.material(kind.material(), data.level()).copy().withStyle(ChatFormatting.GRAY));
		data.health().ifPresent(health -> lines.add(Component.translatable("tooltip.ancientwarfarevehicle.health", number(health), number(kind.health() * kind.level(data.level()).health())).withStyle(ChatFormatting.GRAY)));
		kind.traits().forEach(trait -> lines.add(Component.translatable("vehicle_trait.ancientwarfarevehicle." + trait).withStyle(ChatFormatting.BLUE)));
	}

	public static String number(float value) {
		return Math.abs(value - Math.round(value)) < 0.05F ? Integer.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
	}
}
