package net.shadowmage.ancientwarfare.structure.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/** Fills a box, its sides, a lake or a layer with a block. The keys choose how, what and where, as in 1.12.2. */
public class ConstructionToolItem extends Item implements KeyItem {
	/** How far a lake or a layer is followed in each direction. */
	private static final int FAR = 40;

	public enum Mode implements StringRepresentable {
		/** What hangs together, downwards. */
		LAKE_FILL,
		/** What hangs together in one layer. */
		LAYER_FILL,
		SOLID_FILL,
		/** The six sides of the box. */
		BOX_FILL;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}

		boolean wantsBox() {
			return this == SOLID_FILL || this == BOX_FILL;
		}
	}

	public record Settings(Mode mode, Optional<BlockState> block, Optional<BlockPos> first, Optional<BlockPos> second) {
		public static final Settings NEW = new Settings(Mode.SOLID_FILL, Optional.empty(), Optional.empty(), Optional.empty());
		public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(StringRepresentable.fromEnum(Mode::values).optionalFieldOf("mode", Mode.SOLID_FILL).forGetter(Settings::mode),
				BlockState.CODEC.optionalFieldOf("block").forGetter(Settings::block), BlockPos.CODEC.optionalFieldOf("first").forGetter(Settings::first),
				BlockPos.CODEC.optionalFieldOf("second").forGetter(Settings::second)).apply(i, Settings::new));
	}

	public ConstructionToolItem(Properties properties) {
		super(properties);
	}

	public static Settings settings(ItemStack stack) {
		return stack.getOrDefault(AWStructureComponents.CONSTRUCTION, Settings.NEW);
	}

	/** The block the player points at, also water; with sneaking the space before it. */
	@Nullable
	public static BlockPos pointed(Player player) {
		BlockHitResult hit = KeyItem.target(player, true);
		return hit == null ? null : player.isSecondaryUseActive() ? hit.getBlockPos().relative(hit.getDirection()) : hit.getBlockPos();
	}

	@Override
	public boolean listensTo(ItemStack stack, int key) {
		return true;
	}

	@Override
	public void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key) {
		if (!AWStructureNetwork.allowed(player)) {
			return;
		}
		Settings old = settings(stack);
		BlockPos at = pointed(player);
		if (at == null && key >= 2 && key <= 4) {
			return;
		}
		Settings now = switch (key) {
			case 1 -> new Settings(Mode.values()[(old.mode.ordinal() + 1) % Mode.values().length], old.block, old.first, old.second);
			case 2 -> new Settings(old.mode, Optional.of(player.level().getBlockState(at)), old.first, old.second);
			case 3 -> new Settings(old.mode, old.block, Optional.of(at.immutable()), old.second);
			case 4 -> new Settings(old.mode, old.block, old.first, Optional.of(at.immutable()));
			default -> new Settings(old.mode, old.block, Optional.empty(), Optional.empty());
		};
		stack.set(AWStructureComponents.CONSTRUCTION, now);
		player.displayClientMessage(switch (key) {
			case 1 -> line("mode", mode(now.mode));
			case 2 -> line("fill_block", now.block.get().getBlock().getName());
			case 3 -> line("set_pos_1", at.toShortString());
			case 4 -> line("set_pos_2", at.toShortString());
			default -> Component.translatable("guistrings.construction.clear_positions");
		}, true);
	}

	private static Component mode(Mode mode) {
		return Component.translatable("gui.ancientwarfarestructure.construction." + mode.getSerializedName());
	}

	private static Component line(String key, Object value) {
		return Component.translatable("guistrings.construction." + key).append(": ").append(value instanceof Component c ? c : Component.literal(value.toString()));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer server && AWStructureNetwork.allowed(server)) {
			player.displayClientMessage(work(server, settings(stack)), true);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	/** @return what came of it */
	private static Component work(ServerPlayer player, Settings s) {
		ServerLevel level = player.serverLevel();
		if (s.block.isEmpty() || s.mode.wantsBox() && (s.first.isEmpty() || s.second.isEmpty())) {
			return Component.translatable("message.ancientwarfarestructure.construction.incomplete");
		}
		Set<BlockPos> places;
		if (s.mode.wantsBox()) {
			BoundingBox box = BoundingBox.fromCorners(s.first.get(), s.second.get());
			long size = (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
			int most = level.getGameRules().getInt(GameRules.RULE_COMMAND_MODIFICATION_BLOCK_LIMIT); // the limit of /fill, or one wrong corner stops the server
			if (size > most) {
				return Component.translatable("message.ancientwarfarestructure.construction.too_large", size, most);
			}
			if (!level.hasChunksAt(s.first.get(), s.second.get())) {
				return Component.translatable("message.ancientwarfarestructure.construction.not_loaded");
			}
			places = new LinkedHashSet<>();
			for (BlockPos p : BlockPos.betweenClosed(s.first.get(), s.second.get())) {
				if (s.mode == Mode.SOLID_FILL || p.getX() == box.minX() || p.getX() == box.maxX() || p.getY() == box.minY() || p.getY() == box.maxY() || p.getZ() == box.minZ() || p.getZ() == box.maxZ()) {
					places.add(p.immutable());
				}
			}
		} else {
			BlockPos at = pointed(player);
			if (at == null) {
				return Component.translatable("message.ancientwarfarestructure.construction.incomplete");
			}
			places = connected(level, at, s.mode == Mode.LAKE_FILL);
		}
		int done = 0;
		for (BlockPos p : places) {
			done += level.setBlock(p, s.block.get(), Block.UPDATE_ALL) ? 1 : 0;
		}
		return Component.translatable("message.ancientwarfarestructure.construction.done", done);
	}

	/** Everything like the block there that hangs together with it, sideways and if wanted downwards, slanting as in 1.12.2. */
	static Set<BlockPos> connected(ServerLevel level, BlockPos start, boolean down) {
		BlockState like = level.getBlockState(start);
		Set<BlockPos> all = new LinkedHashSet<>();
		Queue<BlockPos> open = new ArrayDeque<>();
		all.add(start.immutable());
		open.add(start.immutable());
		while (!open.isEmpty()) {
			BlockPos at = open.remove();
			for (Direction side : Direction.Plane.HORIZONTAL) {
				for (int y = 0; y >= (down ? -1 : 0); y--) {
					BlockPos next = at.relative(side).above(y);
					if (Math.abs(next.getX() - start.getX()) <= FAR && start.getY() - next.getY() <= FAR && Math.abs(next.getZ() - start.getZ()) <= FAR && !level.isOutsideBuildHeight(next) && !all.contains(next)
							&& level.isLoaded(next) && level.getBlockState(next) == like) {
						all.add(next);
						open.add(next);
					}
				}
			}
		}
		return all;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		Settings s = settings(stack);
		tooltip.add(line("mode", mode(s.mode)).copy().withStyle(ChatFormatting.GRAY));
		s.block.ifPresent(b -> tooltip.add(line("fill_block", b.getBlock().getName()).copy().withStyle(ChatFormatting.GRAY)));
		if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
			StructureClient.constructionKeys(tooltip);
		}
	}
}
