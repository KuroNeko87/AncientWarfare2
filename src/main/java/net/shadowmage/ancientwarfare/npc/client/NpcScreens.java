package net.shadowmage.ancientwarfare.npc.client;

import net.shadowmage.ancientwarfare.npc.config.AWNpcClientConfig;
import net.minecraft.client.renderer.debug.DebugRenderer;
import java.util.Map;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.minecraft.client.gui.LayeredDraw;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What the baton and the written orders show and hear in the world. */
@EventBusSubscriber(modid = AncientWarfareNpc.MOD_ID, value = Dist.CLIENT)
public final class NpcScreens {
	private NpcScreens() {}

	/** Opens who is in a baton's group. */
	public static void group(InteractionHand hand, Map<UUID, CommandBatonItem.Whereabouts> places) {
		Minecraft.getInstance().setScreen(new GroupScreen(hand, places));
	}

	/** Over the window of the bard, if that is still open. */
	public static void songs(int containerId, net.minecraft.nbt.CompoundTag songs) {
		if (Minecraft.getInstance().screen instanceof NpcScreen window && window.getMenu().containerId == containerId) {
			Minecraft.getInstance().setScreen(new SongScreen(window, containerId, net.shadowmage.ancientwarfare.npc.entity.Songs.read(songs)));
		}
	}

	public static void order(InteractionHand hand) {
		Minecraft.getInstance().setScreen(new OrderScreen(hand));
	}

	/** Mode and size of the group while a baton is held. */
	static final LayeredDraw.Layer BATON = (graphics, delta) -> {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && player.getMainHandItem().getItem() instanceof CommandBatonItem && !Minecraft.getInstance().options.hideGui) {
			ItemStack stack = player.getMainHandItem();
			var text = CommandBatonItem.mode(stack).text().copy().append(" (" + CommandBatonItem.group(stack).size() + ")");
			graphics.drawString(Minecraft.getInstance().font, text, graphics.guiWidth() / 2 + 10, graphics.guiHeight() / 2 + 6, 0xFFFFFF);
		}
	};

	@SubscribeEvent
	public static void scroll(InputEvent.MouseScrollingEvent event) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && player.isShiftKeyDown() && player.getMainHandItem().getItem() instanceof CommandBatonItem && event.getScrollDeltaY() != 0.0D) {
			PacketDistributor.sendToServer(new AWNpcNetwork.TurnBaton(event.getScrollDeltaY() < 0.0D));
			event.setCanceled(true);
		}
	}

	/** Boxes around the group and around the places on an order. */
	@SubscribeEvent
	public static void boxes(RenderLevelStageEvent event) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || player == null) {
			return;
		}
		ItemStack held = player.getMainHandItem();
		boolean baton = held.getItem() instanceof CommandBatonItem;
		if (!baton && !(held.getItem() instanceof OrderItem)) {
			held = player.getOffhandItem();
		}
		if (!baton && !(held.getItem() instanceof OrderItem && AWNpcClientConfig.ORDER_POINTS.get())) {
			return;
		}
		PoseStack pose = event.getPoseStack();
		Vec3 camera = event.getCamera().getPosition();
		var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
		VertexConsumer lines = buffers.getBuffer(RenderType.lines());
		pose.pushPose();
		pose.translate(-camera.x, -camera.y, -camera.z);
		if (baton) {
			Set<UUID> group = new HashSet<>(CommandBatonItem.group(held));
			for (Entity e : group.isEmpty() ? List.<Entity>of() : Minecraft.getInstance().level.entitiesForRendering()) {
				if (e instanceof HiredNpc npc && group.contains(npc.person())) {
					Vec3 moved = e.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)).subtract(e.position());
					LevelRenderer.renderLineBox(pose, lines, e.getBoundingBox().move(moved).inflate(0.08D), 0.3F, 1.0F, 0.3F, 0.9F);
				}
			}
		} else {
			BlockPos last = null;
			for (BlockPos pos : Orders.shown(held, player.level())) {
				LevelRenderer.renderLineBox(pose, lines, new AABB(pos).inflate(0.01D), 1.0F, 0.8F, 0.2F, 0.9F);
				if (last != null) {
					line(pose, lines, last, pos);
				}
				last = pos;
			}
		}
		pose.popPose();
		buffers.endBatch(RenderType.lines());
		List<BlockPos> points = baton ? List.of() : Orders.shown(held, player.level());
		for (int i = 0; i < points.size(); i++) {
			Vec3 at = points.get(i).getCenter();
			DebugRenderer.renderFloatingText(new PoseStack(), buffers, Integer.toString(i + 1), at.x, at.y + 1.1D, at.z, 0xFFFFFFFF, 0.03F);
		}
		buffers.endBatch();
	}

	private static void line(PoseStack pose, VertexConsumer lines, BlockPos from, BlockPos to) {
		Vec3 a = Vec3.atBottomCenterOf(from).add(0.0D, 1.1D, 0.0D);
		Vec3 b = Vec3.atBottomCenterOf(to).add(0.0D, 1.1D, 0.0D);
		Vec3 n = b.subtract(a).normalize();
		for (Vec3 p : new Vec3[] {a, b}) {
			lines.addVertex(pose.last(), (float) p.x, (float) p.y, (float) p.z).setColor(1.0F, 0.8F, 0.2F, 0.6F).setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
		}
	}
}
