package net.shadowmage.ancientwarfare.structure.legacy;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;

import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Settings of this mod's own items from before 1.21, when each item kept them in one free-form tag. Minecraft's upgrade puts that tag away as
 * "custom_data"; here it becomes the components the items read now. Only for files of older versions, never while playing.
 */
public final class OldItems {
	private static final String CUSTOM = "minecraft:custom_data";
	private static final Set<String> SELECTIONS = Set.of("ancientwarfarestructure:structure_scanner", "ancientwarfarestructure:structure_builder", "ancientwarfarestructure:construction_plan");

	/** One item with damage values in 1.12.2, several items now. In the order of those values. */
	private static final Map<String, List<String>> SEPARATE = Map.of(
			"ancientwarfare:backpack", List.of("backpack_0", "backpack_1", "backpack_2", "backpack_3"),
			"ancientwarfarenpc:bard_instrument", List.of("bard_instrument_lute", "bard_instrument_flute", "bard_instrument_harp", "bard_instrument_drum"));

	private OldItems() {}

	/** Before Minecraft's upgrade, which forgets the damage values of items it does not know. */
	static void separateAll(Tag saved) {
		if (saved instanceof ListTag list) {
			list.forEach(OldItems::separateAll);
		} else if (saved instanceof CompoundTag tag) {
			tag.getAllKeys().forEach(k -> separateAll(tag.get(k)));
			String id = tag.getString("id");
			List<String> now = SEPARATE.get(id);
			if (now != null) {
				tag.putString("id", id.substring(0, id.indexOf(':') + 1) + now.get(Math.floorMod(tag.getInt("Damage"), now.size())));
				tag.remove("Damage");
			}
		}
	}

	/** Goes through everything that was saved and changes the items in it. {@code item} upgrades one stack that lay hidden inside such a tag. */
	public static void settle(Tag saved, UnaryOperator<CompoundTag> item) {
		if (saved instanceof CompoundTag tag) {
			List.copyOf(tag.getAllKeys()).forEach(k -> settle(tag.get(k), item));
			if (tag.contains("id", Tag.TAG_STRING) && tag.getCompound("components").contains(CUSTOM, Tag.TAG_COMPOUND)) {
				CompoundTag components = tag.getCompound("components");
				components(tag.getString("id"), components, components.getCompound(CUSTOM), item);
				if (components.getCompound(CUSTOM).isEmpty()) {
					components.remove(CUSTOM);
				}
				if (components.isEmpty()) {
					tag.remove("components");
				}
			}
		} else if (saved instanceof ListTag list && list.getElementType() == Tag.TAG_COMPOUND) {
			list.forEach(t -> settle(t, item));
		}
	}

	private static void components(String id, CompoundTag out, CompoundTag old, UnaryOperator<CompoundTag> item) {
		if (id.startsWith("ancientwarfarestructure:") && old.contains("variant")) { // the wood of our furniture
			CompoundTag state = new CompoundTag();
			state.putString("variant", old.getString("variant"));
			out.put("minecraft:block_state", state);
			old.remove("variant");
		}
		if (SELECTIONS.contains(id)) {
			if (!old.getString("building").isEmpty()) {
				out.putString("ancientwarfarestructure:building", old.getString("building"));
			}
			List.copyOf(old.getAllKeys()).forEach(old::remove); // places in another world
			return;
		}
		switch (id) {
			case "ancientwarfarenpc:coin" -> {
				if (!old.getString("metal").isEmpty()) {
					out.putString("ancientwarfarenpc:metal", old.getString("metal"));
				}
				old.remove("metal");
			}
			case "ancientwarfarenpc:npc_spawner" -> {
				if (!old.getString("npcType").isEmpty()) {
					out.putString("ancientwarfarenpc:npc_kind", old.getString("npcType"));
				}
				if (old.contains("npcStoredData", Tag.TAG_COMPOUND)) {
					out.put("ancientwarfarenpc:npc_portrait", portrait(old.getCompound("npcStoredData"), item));
					out.putInt("minecraft:max_stack_size", 1);
				}
				old.remove("npcType");
				old.remove("npcStoredData");
			}
			case "ancientwarfare:research_note" -> {
				String goal = old.getString("researchName");
				goal = goal.startsWith("research.") ? goal.substring(9) : goal; // as the oldest ones were written
				if (goal.matches("[a-z0-9_]+")) {
					out.putString("ancientwarfare:research", "ancientwarfare:" + goal);
				}
				old.remove("researchName");
			}
			case "ancientwarfare:research_book" -> {
				if (old.hasUUID("researcher")) {
					CompoundTag who = new CompoundTag();
					who.put("id", old.get("researcher"));
					who.putString("name", old.getString("researcherName"));
					out.put("ancientwarfare:researcher", who);
				}
				old.remove("researcher");
				old.remove("researcherName");
			}
			case "ancientwarfarenpc:combat_order" -> {
				CompoundTag orders = old.getCompound("orders");
				ListTag points = new ListTag();
				for (Tag t : orders.getList("pointList", Tag.TAG_LONG)) {
					points.add(pos(((LongTag) t).getAsLong()));
				}
				if (!points.isEmpty() && !orders.getString("dim").isEmpty()) {
					CompoundTag patrol = new CompoundTag();
					patrol.putString("dimension", orders.getString("dim"));
					patrol.put("points", points);
					out.put("ancientwarfarenpc:patrol", patrol);
				}
				old.remove("orders");
			}
			case "ancientwarfarenpc:upkeep_order" -> {
				CompoundTag orders = old.getCompound("orders");
				if (orders.contains("upkeepPosition") && !orders.getString("dim").isEmpty()) {
					CompoundTag upkeep = new CompoundTag();
					upkeep.put("pos", pos(orders.getLong("upkeepPosition")));
					upkeep.putString("dimension", orders.getString("dim"));
					if (!orders.getString("side").isEmpty()) {
						upkeep.putString("side", orders.getString("side"));
					}
					upkeep.putInt("amount", orders.getInt("upkeepAmount"));
					out.put("ancientwarfarenpc:upkeep", upkeep);
				}
				old.remove("orders");
			}
			default -> {
				if (id.startsWith("ancientwarfare:") && id.endsWith("_hammer") && old.contains("workMode")) {
					out.putBoolean("ancientwarfare:work_mode", old.getBoolean("workMode"));
					old.remove("workMode");
				}
			}
		}
	}

	private static IntArrayTag pos(long packed) {
		BlockPos p = BlockPos.of(packed);
		return new IntArrayTag(new int[] {p.getX(), p.getY(), p.getZ()});
	}

	/** Mercenaries that traders of 1.12.2 sell carry their equipment in a list with numbered slots: hands, then feet to head. */
	private static CompoundTag portrait(CompoundTag old, UnaryOperator<CompoundTag> item) {
		CompoundTag out = old.copy();
		if (old.contains("equipment", Tag.TAG_LIST)) {
			out.remove("equipment");
			ListTag hands = new ListTag();
			ListTag armor = new ListTag();
			for (int i = 0; i < 6; i++) {
				(i < 2 ? hands : armor).add(new CompoundTag());
			}
			for (Tag t : old.getList("equipment", Tag.TAG_COMPOUND)) {
				CompoundTag one = ((CompoundTag) t).copy();
				int slot = one.getInt("slotNum");
				one.remove("slotNum");
				if (slot >= 0 && slot < 6 && !one.getString("id").isEmpty()) {
					(slot < 2 ? hands : armor).set(slot < 2 ? slot : slot - 2, item.apply(one));
				}
			}
			out.put("HandItems", hands);
			out.put("ArmorItems", armor);
			return out;
		}
		for (String key : List.of("HandItems", "ArmorItems")) {
			ListTag list = out.getList(key, Tag.TAG_COMPOUND);
			for (int i = 0; i < list.size(); i++) {
				if (!list.getCompound(i).isEmpty()) {
					list.set(i, item.apply(list.getCompound(i)));
				}
			}
		}
		for (String key : List.of("ordersStack", "upkeepStack")) {
			if (out.contains(key)) {
				out.put(key, item.apply(out.getCompound(key)));
			}
		}
		return out;
	}
}
