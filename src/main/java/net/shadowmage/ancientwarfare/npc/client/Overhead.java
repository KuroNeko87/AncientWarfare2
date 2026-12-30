package net.shadowmage.ancientwarfare.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.scores.PlayerTeam;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcClientConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.entity.NpcTask;
import net.shadowmage.ancientwarfare.npc.network.Views;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Names, health and the icons of what somebody is doing. */
final class Overhead {
	private static final double FAR = 48.0D * 48.0D;
	private static final float SIZE = 16.0F;
	private static final RenderType[] ICONS = Arrays.stream(NpcTask.values()).map(t -> RenderType.text(new ResourceLocation(AncientWarfareNpc.MOD_ID, t.icon()))).toArray(RenderType[]::new);

	private Overhead() {}

	/** What to write over the head, or null for nothing beyond what vanilla does. */
	@Nullable
	static Component label(Npc npc) {
		boolean hostile = Views.of(npc) == Views.View.HOSTILE;
		if (!(hostile ? AWNpcClientConfig.HOSTILE_NAMES : AWNpcClientConfig.FRIENDLY_NAMES).get()) {
			return null;
		}
		MutableComponent name = npc.getDisplayName().copy();
		if ((hostile ? AWNpcClientConfig.HOSTILE_HEALTH : AWNpcClientConfig.FRIENDLY_HEALTH).get()) {
			name.append(String.format(Locale.ROOT, " %.1f", npc.getHealth()));
		}
		if (hostile) {
			return name.withStyle(ChatFormatting.RED);
		}
		if (npc instanceof HiredNpc hired && Views.of(npc) != Views.View.MINE) {
			PlayerTeam team = AWNpcClientConfig.TEAM_COLORS.get() ? npc.level().getScoreboard().getPlayersTeam(hired.ownerName()) : null;
			return name.withStyle(team == null || team.getColor().getColor() == null ? ChatFormatting.GRAY : team.getColor());
		}
		return name;
	}

	/** Icons side by side, turned to the viewer. */
	static void tasks(Npc npc, PoseStack pose, MultiBufferSource buffers) {
		int tasks = npc.tasks();
		var camera = Minecraft.getInstance().getEntityRenderDispatcher();
		if (tasks == 0 || Views.of(npc) != Views.View.MINE || !AWNpcClientConfig.TASKS.get() || camera.distanceToSqr(npc) > FAR || Minecraft.getInstance().options.hideGui) {
			return;
		}
		List<NpcTask> shown = Arrays.stream(NpcTask.values()).filter(t -> (tasks & t.bit()) != 0).toList();
		pose.pushPose();
		pose.translate(0.0F, npc.getNameTagOffsetY() + (label(npc) != null || npc.hasCustomName() && camera.crosshairPickEntity == npc ? 0.3F : -0.1F), 0.0F);
		pose.mulPose(camera.cameraOrientation());
		pose.scale(-0.025F, -0.025F, 0.025F);
		Matrix4f at = pose.last().pose();
		float x = -shown.size() * SIZE / 2.0F;
		for (NpcTask task : shown) {
			VertexConsumer buffer = buffers.getBuffer(ICONS[task.ordinal()]);
			corner(buffer, at, x, -SIZE, 0.0F, 0.0F);
			corner(buffer, at, x, 0.0F, 0.0F, 1.0F);
			corner(buffer, at, x + SIZE, 0.0F, 1.0F, 1.0F);
			corner(buffer, at, x + SIZE, -SIZE, 1.0F, 0.0F);
			x += SIZE;
		}
		pose.popPose();
	}

	private static void corner(VertexConsumer buffer, Matrix4f at, float x, float y, float u, float v) {
		buffer.vertex(at, x, y, 0.0F).color(255, 255, 255, 255).uv(u, v).uv2(LightTexture.FULL_BRIGHT).endVertex();
	}
}
