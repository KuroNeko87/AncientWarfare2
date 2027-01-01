package net.shadowmage.ancientwarfare.npc.item;

import net.shadowmage.ancientwarfare.core.api.KeyItem;
import java.util.Optional;
import java.util.Map;
import java.util.LinkedHashMap;
import net.shadowmage.ancientwarfare.npc.person.People;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.UUIDUtil;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.npc.entity.Food;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Commands from afar. A click on one of your people adds them to the group or removes them; a click on anything else gives the group the chosen
 * command there. With sneaking, a click on your own people counts as "anything else", to have somebody guarded. The server looks for itself where the
 * player points, so there is nothing a client could claim.
 */
public class CommandBatonItem extends SwordItem implements KeyItem {
	public static final double RANGE = 120.0D;
	public static final int MAX_GROUP = 64;

	public enum Mode implements StringRepresentable {
		CLEAR, ATTACK, MOVE, SET_HOME, CLEAR_HOME, SET_UPKEEP, CLEAR_UPKEEP,
		/** Shows who is in the group, to remove people who are not here. */
		MEMBERS;

		public Component text() {
			return Component.translatable("baton.ancientwarfarenpc." + name().toLowerCase(java.util.Locale.ROOT));
		}

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		/** Whether it matters where the player points. */
		boolean aimed() {
			return this == ATTACK || this == MOVE || this == SET_HOME || this == SET_UPKEEP;
		}
	}

	/** Somebody in the group. The name is only for the list, while they are away. */
	public record Member(UUID person, Component name) {
		private static final Codec<Member> FULL = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("person").forGetter(Member::person),
				ComponentSerialization.CODEC.optionalFieldOf("name", Component.empty()).forGetter(Member::name)).apply(i, Member::new));
		/** Alpha 9 wrote only the UUID. */
		public static final Codec<Member> CODEC = Codec.withAlternative(FULL, UUIDUtil.CODEC, id -> new Member(id, Component.empty()));
		public static final StreamCodec<RegistryFriendlyByteBuf, Member> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Member::person, ComponentSerialization.STREAM_CODEC, Member::name, Member::new);

		static Member of(HiredNpc npc) {
			return new Member(npc.person(), npc.getName().copy());
		}

		public Component label() {
			return name.getString().isEmpty() ? Component.translatable("gui.ancientwarfarenpc.group.somebody") : name;
		}
	}

	public enum Whereabouts {
		HERE, ELSEWHERE,
		/** Has a body, but not in a loaded place. */
		FAR,
		/** Has no body: packed up, waiting for a priest, or lost. */
		GONE, NOT_YOURS;

		public Component text() {
			return Component.translatable("gui.ancientwarfarenpc.group." + name().toLowerCase(java.util.Locale.ROOT));
		}
	}

	public CommandBatonItem(Tier tier, Properties properties) {
		super(tier, properties.attributes(createAttributes(tier, 3, -2.3F)));
	}

	public static Mode mode(ItemStack stack) {
		return stack.getOrDefault(NpcComponents.BATON_MODE, Mode.MOVE);
	}

	public static void turn(ServerPlayer player, ItemStack stack, int by) {
		Mode mode = Mode.values()[Math.floorMod(mode(stack).ordinal() + Integer.signum(by), Mode.values().length)];
		setMode(stack, mode);
		player.displayClientMessage(mode.text(), true);
	}

	public static void setMode(ItemStack stack, Mode mode) {
		stack.set(NpcComponents.BATON_MODE, mode);
	}

	/** Everybody who was added, present or not. */
	public static List<Member> members(ItemStack stack) {
		return stack.getOrDefault(NpcComponents.BATON_GROUP, List.of());
	}

	/** Who they are; not the UUIDs of entities. */
	public static List<UUID> group(ItemStack stack) {
		return members(stack).stream().map(Member::person).toList();
	}

	private static void setGroup(ItemStack stack, List<Member> members) {
		stack.set(NpcComponents.BATON_GROUP, List.copyOf(members));
	}

	/** Strikes one person off the list, wherever they are, or everybody. */
	public static void leave(ItemStack stack, Optional<UUID> person) {
		setGroup(stack, person.isEmpty() ? List.of() : members(stack).stream().filter(m -> !m.person().equals(person.get())).toList());
	}

	/** Where somebody of the group is, as seen by this player. Loads nothing. */
	public static Whereabouts whereabouts(ServerPlayer player, UUID person) {
		HiredNpc npc = People.find(player.server, person);
		if (npc == null) {
			return People.hasBody(player.server, person) ? Whereabouts.FAR : Whereabouts.GONE;
		}
		return !npc.mayCommand(player) ? Whereabouts.NOT_YOURS : npc.level() == player.level() ? Whereabouts.HERE : Whereabouts.ELSEWHERE;
	}

	/** Those of the group who are here, alive and listen to this player now. */
	private static List<HiredNpc> present(ServerPlayer player, ItemStack stack) {
		return group(stack).stream().filter(id -> whereabouts(player, id) == Whereabouts.HERE).map(id -> People.find(player.server, id)).toList();
	}

	private static void showGroup(ServerPlayer player, ItemStack stack) {
		Map<UUID, Whereabouts> places = new LinkedHashMap<>();
		List<Member> members = new ArrayList<>();
		for (Member m : members(stack)) {
			Whereabouts place = whereabouts(player, m.person());
			places.put(m.person(), place);
			members.add(place == Whereabouts.HERE || place == Whereabouts.ELSEWHERE ? Member.of(People.find(player.server, m.person())) : m); // may have a new name
		}
		setGroup(stack, members);
		AWNpcNetwork.send(player, new AWNpcNetwork.ShowGroup(stack == player.getOffhandItem() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, places));
	}

	private static HitResult look(Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0F).scale(RANGE));
		BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(player.level(), player, eye, stop, player.getBoundingBox().expandTowards(stop.subtract(eye)).inflate(1.0D),
				e -> e instanceof LivingEntity && !e.isSpectator() && e.isPickable() && e != player.getVehicle(), 0.3F);
		return entity != null ? entity : block;
	}

	/** One click, wherever it came from. */
	public static void point(ServerPlayer player, ItemStack stack, HitResult at) {
		Entity target = at instanceof EntityHitResult hit ? hit.getEntity() : null;
		boolean list = mode(stack) == Mode.MEMBERS && !members(stack).isEmpty(); // then a click anywhere only shows it
		if (target instanceof HiredNpc npc && !player.isSecondaryUseActive() && !list) {
			if (!npc.mayCommand(player)) {
				player.displayClientMessage(npc.refusal(), true);
				return;
			}
			List<Member> group = new ArrayList<>(members(stack));
			boolean added = !group.removeIf(m -> m.person().equals(npc.person()));
			if (added && group.size() >= MAX_GROUP) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.group_full", MAX_GROUP), true);
				return;
			}
			if (added) {
				group.add(Member.of(npc));
			}
			setGroup(stack, group);
			player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.group_" + (added ? "added" : "removed"), npc.getDisplayName(), group.size()), true);
			return;
		}
		BlockPos pos = target == null && at instanceof BlockHitResult hit && at.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
		command(player, stack, mode(stack), pos, target instanceof LivingEntity living ? living : null);
	}

	private static void command(ServerPlayer player, ItemStack stack, Mode mode, @Nullable BlockPos pos, @Nullable LivingEntity target) {
		int all = members(stack).size();
		if (mode == Mode.MEMBERS && all > 0) {
			showGroup(player, stack);
			return;
		}
		List<HiredNpc> group = present(player, stack);
		String problem = all == 0 ? "group_empty" : group.isEmpty() ? "group_away" : mode.aimed() && pos == null && target == null ? "points_nowhere"
				: (mode == Mode.SET_HOME || mode == Mode.SET_UPKEEP) && pos == null ? "needs_block" : mode == Mode.SET_UPKEEP && !Food.isLarder((ServerLevel) player.level(), pos) ? "no_larder" : null;
		if (problem != null) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarenpc." + problem, pos == null ? "" : pos.toShortString(), 0, all), true);
			return;
		}
		BlockPos goal = pos == null || mode == Mode.SET_UPKEEP ? pos : pos.above();
		group.forEach(npc -> npc.obey(mode, goal, target));
		player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.commanded" + (group.size() < all ? "_some" : ""), mode.text(), group.size(), all), true);
	}

	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		if (context.getPlayer() instanceof ServerPlayer player) {
			point(player, stack, new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer server) {
			point(server, stack, look(player));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	/** The mode and the group change often; the hand should not bob each time. */
	@Override
	public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
		return slotChanged || old.getItem() != now.getItem();
	}

	@Override
	public boolean listensTo(ItemStack stack, int key) {
		return key == 1;
	}

	@Override
	public void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key) {
		point(player, stack, look(player));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.baton.mode", mode(stack).text(), group(stack).size()).withStyle(ChatFormatting.GRAY));
		for (int i = 1; i <= 3; i++) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.baton." + i).withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
