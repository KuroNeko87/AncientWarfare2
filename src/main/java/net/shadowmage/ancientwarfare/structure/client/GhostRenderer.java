package net.shadowmage.ancientwarfare.structure.client;

import org.joml.Matrix4f;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.shadowmage.ancientwarfare.structure.item.ConstructionToolItem;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.Preview;

import javax.annotation.Nullable;

/** Draws the see-through building and the selection outlines. The building is baked once and then only drawn. */
final class GhostRenderer {
	private static final float ALPHA = 0.6F;
	@Nullable
	private static Preview preview;
	@Nullable
	private static VertexBuffer mesh;

	private GhostRenderer() {}

	static void set(@Nullable Preview next) {
		if (mesh != null) {
			mesh.close();
			mesh = null;
		}
		preview = next == null || next.box() == null ? null : next;
		if (preview != null && preview.runs().length > 0) {
			bake(preview);
		}
	}

	static boolean active() {
		return preview != null;
	}

	static boolean baked() {
		return mesh != null;
	}

	private static void bake(Preview from) {
		BoundingBox box = from.box();
		BlockState[] cells = new BlockState[box.getXSpan() * box.getYSpan() * box.getZSpan()];
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(from.runs()));
		for (int i = 0; i < cells.length && buf.isReadable(); ) {
			int id = buf.readVarInt();
			BlockState state = id == 0 ? Blocks.AIR.defaultBlockState() : Block.stateById(id);
			for (int n = buf.readVarInt(); n > 0 && i < cells.length; n--) {
				cells[i++] = state;
			}
		}
		Ghost ghost = new Ghost(box, cells);
		try (ByteBufferBuilder memory = new ByteBufferBuilder(1 << 20)) {
			bake(box, ghost, new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK));
		}
	}

	private static void bake(BoundingBox box, Ghost ghost, BufferBuilder builder) {
		VertexConsumer faded = new Faded(builder);
		BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
		RandomSource random = RandomSource.create();
		PoseStack pose = new PoseStack();
		for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			BlockState state = ghost.getBlockState(pos);
			if (state.getRenderShape() != RenderShape.MODEL) {
				continue; // chests, banners and fluids are left out of the ghost, not out of the building
			}
			pose.pushPose();
			pose.translate(pos.getX() - box.minX(), pos.getY() - box.minY(), pos.getZ() - box.minZ());
			BakedModel model = blocks.getBlockModel(state);
			random.setSeed(state.getSeed(pos));
			for (RenderType layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
				blocks.renderBatched(state, pos, ghost, pose, faded, true, random, ModelData.EMPTY, layer);
			}
			pose.popPose();
		}
		MeshData rendered = builder.build();
		if (rendered != null) {
			mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
			mesh.bind();
			mesh.upload(rendered);
			VertexBuffer.unbind();
		}
	}

	static void render(RenderLevelStageEvent event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}
		Vec3 camera = event.getCamera().getPosition();
		PoseStack pose = event.getPoseStack();
		if (preview != null) {
			BoundingBox box = preview.box();
			if (mesh != null) {
				Matrix4f at = new Matrix4f(event.getModelViewMatrix()).translate((float) (box.minX() - camera.x), (float) (box.minY() - camera.y), (float) (box.minZ() - camera.z));
				RenderType type = RenderType.translucent();
				type.setupRenderState();
				ShaderInstance shader = net.minecraft.client.renderer.GameRenderer.getRendertypeTranslucentShader();
				if (shader.CHUNK_OFFSET != null) {
					shader.CHUNK_OFFSET.set(0.0F, 0.0F, 0.0F);
				}
				mesh.bind();
				mesh.drawWithShader(at, event.getProjectionMatrix(), shader);
				VertexBuffer.unbind();
				type.clearRenderState();
			}
			outline(pose, camera, AABB.of(box), 0.4F, 0.8F, 1.0F);
			outline(pose, camera, new AABB(preview.entrance()), 0.3F, 1.0F, 0.3F);
		}
		net.minecraft.world.item.ItemStack tool = mc.player.getMainHandItem().getItem() instanceof ConstructionToolItem ? mc.player.getMainHandItem() : mc.player.getOffhandItem();
		if (tool.getItem() instanceof ConstructionToolItem) {
			ConstructionToolItem.Settings settings = ConstructionToolItem.settings(tool);
			BlockPos pointed = ConstructionToolItem.pointed(mc.player);
			BlockPos first = settings.first().orElse(pointed);
			BlockPos second = settings.second().orElse(pointed);
			if (first != null && second != null) {
				outline(pose, camera, AABB.of(BoundingBox.fromCorners(first, second)), 1.0F, 1.0F, 1.0F);
			}
			if (pointed != null) {
				outline(pose, camera, new AABB(pointed), 1.0F, 0.0F, 0.0F);
			}
		}
		ItemStackView held = ItemStackView.of(mc.player.getMainHandItem(), mc.player.getOffhandItem());
		if (held != null && StructureScannerItem.inDimension(held.stack, mc.level)) {
			BlockPos from = StructureScannerItem.get(held.stack, StructureScannerItem.FROM);
			BlockPos to = StructureScannerItem.get(held.stack, StructureScannerItem.TO);
			BlockPos entrance = StructureScannerItem.get(held.stack, StructureScannerItem.ENTRANCE);
			if (from != null) {
				outline(pose, camera, AABB.of(BoundingBox.fromCorners(from, to == null ? from : to)), 1.0F, 1.0F, 1.0F);
			}
			if (entrance != null) {
				outline(pose, camera, new AABB(entrance), 0.3F, 1.0F, 0.3F);
				Direction facing = StructureScannerItem.facing(held.stack);
				outline(pose, camera, new AABB(entrance).deflate(0.3D).move(facing.getStepX(), 0, facing.getStepZ()), 1.0F, 0.8F, 0.2F);
			}
		}
	}

	private record ItemStackView(net.minecraft.world.item.ItemStack stack) {
		@Nullable
		static ItemStackView of(net.minecraft.world.item.ItemStack... stacks) {
			for (net.minecraft.world.item.ItemStack stack : stacks) {
				if (stack.getItem() instanceof StructureScannerItem) {
					return new ItemStackView(stack);
				}
			}
			return null;
		}
	}

	private static void outline(PoseStack pose, Vec3 camera, AABB box, float r, float g, float b) {
		MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
		LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), box.inflate(0.005D).move(-camera.x, -camera.y, -camera.z), r, g, b, 1.0F);
		buffers.endBatch(RenderType.lines());
	}

	/** Passes everything through with less alpha. */
	private record Faded(VertexConsumer to) implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			to.addVertex(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			to.setColor(r, g, b, (int) (a * ALPHA));
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			to.setUv(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			to.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			to.setUv2(u, v);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			to.setNormal(x, y, z);
			return this;
		}
	}

	/** The building as a tiny lit world, so that hidden faces are skipped and biome colours match the place. */
	private record Ghost(BoundingBox box, BlockState[] cells) implements BlockAndTintGetter {
		@Override
		public BlockState getBlockState(BlockPos pos) {
			if (!box.isInside(pos)) {
				return Blocks.AIR.defaultBlockState();
			}
			BlockState state = cells[((pos.getY() - box.minY()) * box.getZSpan() + pos.getZ() - box.minZ()) * box.getXSpan() + pos.getX() - box.minX()];
			return state == null ? Blocks.AIR.defaultBlockState() : state;
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Nullable
		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public float getShade(Direction direction, boolean shade) {
			return Minecraft.getInstance().level.getShade(direction, shade);
		}

		@Override
		public LevelLightEngine getLightEngine() {
			return Minecraft.getInstance().level.getLightEngine();
		}

		@Override
		public int getBrightness(LightLayer layer, BlockPos pos) {
			return 15;
		}

		@Override
		public int getRawBrightness(BlockPos pos, int darkening) {
			return 15;
		}

		@Override
		public int getBlockTint(BlockPos pos, ColorResolver resolver) {
			return Minecraft.getInstance().level.getBlockTint(pos, resolver);
		}

		@Override
		public int getHeight() {
			return Minecraft.getInstance().level.getHeight();
		}

		@Override
		public int getMinBuildHeight() {
			return Minecraft.getInstance().level.getMinBuildHeight();
		}
	}
}
