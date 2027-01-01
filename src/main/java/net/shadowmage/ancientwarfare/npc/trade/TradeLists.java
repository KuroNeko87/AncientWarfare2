package net.shadowmage.ancientwarfare.npc.trade;

import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.minecraft.core.HolderLookup;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.building.PackWriter;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Lists of offers that can be given to any trader, from data/&lt;namespace&gt;/aw_trades. */
public class TradeLists extends SimpleJsonResourceReloadListener {
	/** @param faction the only one that uses this list, or empty; @param offers in the form traders are saved in, with the items as written in the file */
	public record TradeList(String title, String faction, CompoundTag offers) {
		/** The offers with the items there are in this game. */
		public Offers create(HolderLookup.Provider registries) {
			CompoundTag tag = offers.copy();
			Offers.resolve(tag, TradeLists::item, o -> {});
			return Offers.read(tag, registries);
		}
	}

	private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static volatile Map<ResourceLocation, TradeList> all = Map.of();
	private final ICondition.IContext conditions;

	public TradeLists(ICondition.IContext conditions) {
		super(new Gson(), "aw_trades");
		this.conditions = conditions;
	}

	public static Map<ResourceLocation, TradeList> all() {
		return all;
	}

	public static void clear() {
		all = Map.of();
	}

	/** Ids of the lists somebody of this faction can use. */
	public static List<String> names(String faction) {
		return all.entrySet().stream().filter(e -> e.getValue().faction().isEmpty() || e.getValue().faction().equals(faction)).map(e -> e.getKey().toString()).toList();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		all = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Trade list {}", e));
		AncientWarfareCore.LOG.info("Loaded {} trade lists", all.size());
	}

	public static Map<ResourceLocation, TradeList> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<ResourceLocation, TradeList> loaded = new TreeMap<>();
		files.forEach((id, json) -> {
			try {
				if (DataFiles.active(json, "trade list", conditions)) {
					loaded.put(id, fromJson(id, json.getAsJsonObject()));
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return loaded;
	}

	private static TradeList fromJson(ResourceLocation id, JsonObject json) {
		ReplacementRule.unknownKeys(json, Set.of(DataFiles.CONDITIONS, "comment", "title", "faction", "offers"), "trade list");
		ListTag list = new ListTag();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "offers")) {
			JsonObject o = GsonHelper.convertToJsonObject(e, "offer");
			ReplacementRule.unknownKeys(o, Set.of("comment", "price", "goods", "stock", "restock_ticks"), "offer");
			CompoundTag offer = new CompoundTag();
			offer.put("inputItems", side(GsonHelper.getAsJsonArray(o, "price")));
			offer.put("outputItems", side(GsonHelper.getAsJsonArray(o, "goods")));
			int stock = GsonHelper.getAsInt(o, "stock", 1);
			if (stock < 0 || stock > Offer.MOST) {
				throw new JsonParseException("stock must be from 0 to " + Offer.MOST);
			}
			offer.putInt("maxAvailable", stock);
			offer.putInt("currentAvailable", stock);
			offer.putInt("refillFrequency", GsonHelper.getAsInt(o, "restock_ticks", 6000));
			list.add(offer);
		}
		if (list.size() > Offers.MOST) {
			throw new JsonParseException("more than " + Offers.MOST + " offers");
		}
		CompoundTag offers = new CompoundTag();
		offers.put("tradeList", list);
		return new TradeList(GsonHelper.getAsString(json, "title", id.getPath()), GsonHelper.getAsString(json, "faction", ""), offers);
	}

	private static ListTag side(JsonArray items) {
		if (items.size() > Offer.SLOTS) {
			throw new JsonParseException("more than " + Offer.SLOTS + " items on one side");
		}
		ListTag out = new ListTag();
		for (JsonElement e : items) {
			CompoundTag item = new CompoundTag();
			item.putInt("slot", out.size());
			JsonObject o = e.isJsonPrimitive() ? new JsonObject() : GsonHelper.convertToJsonObject(e, "item");
			ReplacementRule.unknownKeys(o, Set.of("item", "count", "components"), "item");
			item.putString("id", ResourceLocation.parse(e.isJsonPrimitive() ? e.getAsString() : GsonHelper.getAsString(o, "item")).toString());
			int count = GsonHelper.getAsInt(o, "count", 1);
			if (count < 1 || count > 64) {
				throw new JsonParseException("count must be from 1 to 64");
			}
			item.putInt("count", count);
			if (o.has("components")) {
				item.put("components", ItemData.components(o.get("components")));
			}
			out.add(item);
		}
		return out;
	}

	private static boolean item(CompoundTag tag) {
		ResourceLocation id = ResourceLocation.parse(tag.getString("id"));
		Replacements.Resolution r = Replacements.resolve(ReplacementType.ITEM, id, ItemData.settings(tag.getCompound("components")), ReplacementContext.NONE, null);
		if (r.empty()) {
			return false;
		}
		if (!r.id().equals(id)) {
			tag.putString("id", r.id().toString());
			tag.remove("components"); // settings of another item do not carry over
		}
		return true;
	}

	/** The text of a file with these offers. Also for the converter, whose items need not exist. */
	public static String json(String title, String faction, CompoundTag offers) {
		JsonObject json = new JsonObject();
		json.addProperty("title", title);
		if (!faction.isEmpty()) {
			json.addProperty("faction", faction);
		}
		JsonArray list = new JsonArray();
		for (Tag t : offers.getList("tradeList", Tag.TAG_COMPOUND)) {
			CompoundTag offer = (CompoundTag) t;
			JsonObject o = new JsonObject();
			o.add("price", json(offer.getList("inputItems", Tag.TAG_COMPOUND)));
			o.add("goods", json(offer.getList("outputItems", Tag.TAG_COMPOUND)));
			o.addProperty("stock", offer.getInt("maxAvailable"));
			o.addProperty("restock_ticks", offer.getInt("refillFrequency"));
			list.add(o);
		}
		json.add("offers", list);
		return PRETTY.toJson(json) + "\n";
	}

	private static JsonArray json(ListTag side) {
		JsonArray out = new JsonArray();
		for (Tag t : side) {
			CompoundTag item = (CompoundTag) t;
			JsonObject o = new JsonObject();
			o.addProperty("item", item.getString("id"));
			if (item.contains("count") && item.getInt("count") != 1) {
				o.addProperty("count", item.getInt("count"));
			}
			if (!item.getCompound("components").isEmpty()) {
				o.add("components", ItemData.json(item.getCompound("components")));
			}
			out.add(o);
		}
		return out;
	}

	/** Writes a list into aw_exports as a datapack. It can be used at once; to have it after the next start the pack must be installed. */
	static ResourceLocation export(String name, String faction, Offers offers, HolderLookup.Provider registries) throws IOException {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("trade_lists", (faction.isEmpty() ? "" : faction + "/") + name);
		Path pack = BuildingExporter.root().resolve(id.getNamespace());
		PackWriter.meta(pack, "Trade lists");
		PackWriter.text(pack.resolve("data").resolve(id.getNamespace()).resolve("aw_trades").resolve(id.getPath() + ".json"), json(name, faction, offers.save(registries)));
		Map<ResourceLocation, TradeList> now = new TreeMap<>(all);
		now.put(id, new TradeList(name, faction, offers.save(registries)));
		all = now;
		return id;
	}
}
