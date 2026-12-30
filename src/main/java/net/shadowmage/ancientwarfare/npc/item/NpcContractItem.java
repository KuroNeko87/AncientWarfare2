package net.shadowmage.ancientwarfare.npc.item;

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
 * Somebody to hire. The kind is in the tag "npcType", as in 1.12.2 (npc_spawner); an NPC that was packed up is in "npcStoredData" with everything
 * it carries. Whoever uses the contract becomes the owner.
 */
public class NpcContractItem extends Item {
	private static final String KIND = "npcType";
	private static final String PORTRAIT = "npcStoredData";

	public NpcContractItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(HiredKind kind) {
		ItemStack stack = new ItemStack(AncientWarfareNpc.CONTRACT.get());
		stack.getOrCreateTag().putString(KIND, kind.key());
		return stack;
	}

	@Nullable
	public static HiredKind kind(ItemStack stack) {
		return stack.hasTag() ? HiredKind.byName(stack.getTag().getString(KIND)) : null;
	}

	public static void setPortrait(ItemStack stack, CompoundTag portrait) {
		stack.getOrCreateTag().put(PORTRAIT, portrait);
	}

	@Nullable
	public static CompoundTag portrait(ItemStack stack) {
		return stack.hasTag() && stack.getTag().contains(PORTRAIT) ? upgraded(stack.getTag().getCompound(PORTRAIT)) : null;
	}

	/** Mercenaries that traders of 1.12.2 sell carry their equipment in a list with numbered slots: hands, then feet to head. */
	private static CompoundTag upgraded(CompoundTag portrait) {
		if (!portrait.contains("equipment", Tag.TAG_LIST)) {
			return portrait;
		}
		CompoundTag out = portrait.copy();
		out.remove("equipment");
		ListTag hands = new ListTag();
		ListTag armor = new ListTag();
		for (int i = 0; i < 6; i++) {
			(i < 2 ? hands : armor).add(new CompoundTag());
		}
		for (Tag t : portrait.getList("equipment", Tag.TAG_COMPOUND)) {
			CompoundTag item = (CompoundTag) t;
			int slot = item.getInt("slotNum");
			ResourceLocation id = ResourceLocation.tryParse(item.getString("id"));
			if (slot >= 0 && slot < 6 && id != null) {
				Replacements.Resolution r = Replacements.resolve(ReplacementType.ITEM, id, ReplacementContext.NONE);
				if (!r.empty()) {
					CompoundTag now = item.copy();
					now.putString("id", r.id().toString());
					(slot < 2 ? hands : armor).set(slot < 2 ? slot : slot - 2, now);
				}
			}
		}
		out.put("HandItems", hands);
		out.put("ArmorItems", armor);
		return out;
	}

	/** Puts the person into the world. @return null if there is no room or the contract names nobody */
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
			if (hire(level, context.getItemInHand(), feet, owner) == null) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.no_room"), true);
				return InteractionResult.FAIL;
			}
			if (!player.getAbilities().instabuild) {
				context.getItemInHand().shrink(1);
			}
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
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
			String trade = kind.trade(ItemStack.of(portrait.getList("HandItems", 10).getCompound(0)));
			return Component.translatable("entity.ancientwarfarenpc." + kind.key() + (trade.isEmpty() ? "" : "." + trade));
		}
		return Component.translatable("item.ancientwarfarenpc.npc_spawner.of", Component.translatable("entity.ancientwarfarenpc." + kind.key()));
	}

	/** As text with formatting, or as plain words from 1.12.2. */
	public static Component name(String text) {
		try {
			Component name = Component.Serializer.fromJson(text);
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

	@Override
	public int getMaxStackSize(ItemStack stack) {
		return portrait(stack) == null ? super.getMaxStackSize(stack) : 1;
	}

	/** Neither into shulker boxes nor bundles: a packed soldier can carry a lot already. */
	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.contract").withStyle(ChatFormatting.GRAY));
		CompoundTag portrait = portrait(stack);
		if (portrait != null) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.contract.level", portrait.getCompound("levelingStats").getInt("level")).withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
