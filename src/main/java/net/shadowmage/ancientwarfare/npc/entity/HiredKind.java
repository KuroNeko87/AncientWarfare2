package net.shadowmage.ancientwarfare.npc.entity;

import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.minecraft.util.StringRepresentable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.common.ItemAbilities;
import net.shadowmage.ancientwarfare.core.item.HammerItem;
import net.shadowmage.ancientwarfare.core.item.QuillItem;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** People a player can hire. What they hold decides what they do. */
public enum HiredKind implements StringRepresentable {
	COMBAT(30, List.of("soldier", "archer", "medic", "engineer", "commander")),
	WORKER(20, List.of("farmer", "lumberjack", "miner", "craftsman", "researcher")),
	PRIEST(20, List.of()),
	/** Both carry a backpack in the hand. */
	COURIER(20, List.of()),
	TRADER(20, List.of()),
	BARD(20, List.of()),
	/** Mans siege engines and does nothing else. */
	SIEGE_ENGINEER(20, List.of());

	/** Whoever holds one of these heals instead of only fighting. */
	public static final TagKey<Item> MEDIC_TOOLS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(AncientWarfareNpc.MOD_ID, "medic_tools"));

	/** What is written on the order it takes; null if it takes none. */
	@Nullable
	public OrderItem.Kind order() {
		return switch (this) {
			case COMBAT -> OrderItem.Kind.PATROL;
			case WORKER -> OrderItem.Kind.WORK;
			case COURIER -> OrderItem.Kind.ROUTE;
			case TRADER -> OrderItem.Kind.TRADE;
			case PRIEST, BARD, SIEGE_ENGINEER -> null;
		};
	}

	public final double health;
	public final List<String> trades;

	HiredKind(double health, List<String> trades) {
		this.health = health;
		this.trades = trades;
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	@Override
	public String getSerializedName() {
		return key();
	}

	@Nullable
	public static HiredKind byName(String name) {
		for (HiredKind kind : values()) {
			if (kind.key().equals(name)) {
				return kind;
			}
		}
		return null;
	}

	/** "soldier", "miner" and so on; empty with empty hands or something that is no tool of this kind. */
	public String trade(ItemStack tool) {
		if (tool.isEmpty()) {
			return "";
		}
		Item item = tool.getItem();
		return switch (this) {
			case COMBAT -> tool.is(MEDIC_TOOLS) ? "medic" : item instanceof HammerItem ? "engineer" : item instanceof ProjectileWeaponItem ? "archer" : item instanceof CommandBatonItem ? "commander" : "soldier";
			case WORKER -> item instanceof HoeItem || tool.canPerformAction(ItemAbilities.HOE_TILL) ? "farmer" : item instanceof HammerItem ? "craftsman" : item instanceof QuillItem ? "researcher"
					: tool.canPerformAction(ItemAbilities.AXE_DIG) ? "lumberjack" : tool.canPerformAction(ItemAbilities.PICKAXE_DIG) ? "miner" : "";
			case PRIEST, COURIER, TRADER, BARD, SIEGE_ENGINEER -> "";
		};
	}
}
