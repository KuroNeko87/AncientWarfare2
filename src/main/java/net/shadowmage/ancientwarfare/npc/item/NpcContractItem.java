package net.shadowmage.ancientwarfare.npc.item;

import java.util.UUID;
import net.shadowmage.ancientwarfare.npc.person.People;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.RegistryAccess;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Somebody to hire. The kind is in the component "npc_kind"; an NPC that was packed up is in "npc_portrait" with everything
 * it carries. Whoever uses the contract becomes the owner.
 */
public class NpcContractItem extends Item {
	public NpcContractItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(HiredKind kind) {
		ItemStack stack = new ItemStack(AncientWarfareNpc.CONTRACT.get());
		stack.set(NpcComponents.KIND, kind);
		return stack;
	}

	@Nullable
	public static HiredKind kind(ItemStack stack) {
		return stack.get(NpcComponents.KIND);
	}

	public static void setPortrait(ItemStack stack, CompoundTag portrait) {
		stack.set(NpcComponents.PORTRAIT, CustomData.of(portrait));
		stack.set(DataComponents.MAX_STACK_SIZE, 1);
	}

	@Nullable
	public static CompoundTag portrait(ItemStack stack) {
		CustomData portrait = stack.get(NpcComponents.PORTRAIT);
		return portrait == null ? null : equipped(portrait.copyTag());
	}

	/** Who is packed up in there; null if nobody, or if that was before there were persons. */
	@Nullable
	public static UUID person(ItemStack stack) {
		CustomData portrait = stack.get(NpcComponents.PORTRAIT);
		CompoundTag tag = portrait == null ? null : portrait.copyTag();
		return tag != null && tag.hasUUID("person") ? tag.getUUID("person") : null;
	}

	/** With stand-ins for equipment that is not in this game; what has none is left out. */
	private static CompoundTag equipped(CompoundTag portrait) {
		for (String key : List.of("HandItems", "ArmorItems")) {
			for (Tag t : portrait.getList(key, Tag.TAG_COMPOUND)) {
				CompoundTag item = (CompoundTag) t;
				ResourceLocation id = ResourceLocation.tryParse(item.getString("id"));
				if (id != null && !item.getString("id").isEmpty()) {
					Replacements.Resolution r = Replacements.resolve(ReplacementType.ITEM, id, ReplacementContext.NONE);
					item.putString("id", r.empty() ? "minecraft:air" : r.id().toString());
				}
			}
		}
		return portrait;
	}

	/**
	 * Puts the person into the world. A copy of somebody who is in the world already becomes a person of its own; nobody disappears for that.
	 * @return null if there is no room or the contract names nobody; the contract is as it was, whatever happens
	 */
	@Nullable
	public static HiredNpc hire(ServerLevel level, ItemStack stack, BlockPos feet, @Nullable Owner owner) {
		HiredKind kind = kind(stack);
		HiredNpc npc = kind == null ? null : AncientWarfareNpc.HIRED.get(kind).get().create(level);
		if (npc == null) {
			return null;
		}
		CompoundTag portrait = portrait(stack);
		if (portrait != null) {
			npc.resemble(portrait);
			if (npc.person() != null && People.hasBody(level.getServer(), npc.person())) {
				npc.becomeSomebodyNew();
			}
		}
		npc.setOwner(owner);
		npc.moveTo(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
		if (!level.noCollision(npc)) {
			return null;
		}
		npc.setHome(feet);
		return level.addFreshEntity(npc) ? npc : null;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || kind(context.getItemInHand()) == null) {
			return InteractionResult.PASS;
		}
		if (context.getLevel() instanceof ServerLevel level) {
			BlockPos clicked = context.getClickedPos();
			BlockPos feet = level.getBlockState(clicked).getCollisionShape(level, clicked, CollisionContext.empty()).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
			Owner owner = Owner.of(player);
			if (!Access.allows(level, feet, owner, Access.Action.USE)) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.not_here"), true);
				return InteractionResult.FAIL;
			}
			HiredNpc npc = hire(level, context.getItemInHand(), feet, owner);
			if (npc == null) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.no_room"), true);
				return InteractionResult.FAIL;
			}
			UUID was = person(context.getItemInHand());
			if (was != null && !was.equals(npc.person())) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.copy", npc.getDisplayName()), true);
			}
			if (!player.getAbilities().instabuild) {
				context.getItemInHand().shrink(1);
			}
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	/** Which item it holds; that is all the trade depends on. */
	private static ItemStack hand(CompoundTag portrait) {
		ResourceLocation id = ResourceLocation.tryParse(portrait.getList("HandItems", Tag.TAG_COMPOUND).getCompound(0).getString("id"));
		return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
	}

	@Override
	public Component getName(ItemStack stack) {
		HiredKind kind = kind(stack);
		if (kind == null) {
			return super.getName(stack);
		}
		CompoundTag portrait = portrait(stack);
		if (portrait != null) {
			if (portrait.contains("name")) {
				return name(portrait.getString("name"));
			}
			String trade = kind.trade(hand(portrait));
			return Component.translatable("entity.ancientwarfarenpc." + kind.key() + (trade.isEmpty() ? "" : "." + trade));
		}
		return Component.translatable("item.ancientwarfarenpc.npc_spawner.of", Component.translatable("entity.ancientwarfarenpc." + kind.key()));
	}

	/** As text with formatting, or as plain words from 1.12.2. */
	public static Component name(String text) {
		try {
			Component name = Component.Serializer.fromJson(text, RegistryAccess.EMPTY);
			return name == null ? Component.empty() : name;
		}
		catch (com.google.gson.JsonParseException e) {
			return Component.literal(text);
		}
	}

	/** The picture on the paper, for the item model. */
	public static float picture(ItemStack stack) {
		HiredKind kind = kind(stack);
		return kind == null ? 0.0F : (kind.ordinal() + 1) / 10.0F;
	}

	/** Neither into shulker boxes nor bundles: a packed soldier can carry a lot already. */
	@Override
	public boolean canFitInsideContainerItems(ItemStack stack) {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.contract").withStyle(ChatFormatting.GRAY));
		CompoundTag portrait = portrait(stack);
		if (portrait != null) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.contract.level", portrait.getCompound("levelingStats").getInt("level")).withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
