package net.shadowmage.ancientwarfare.structure.legacy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.DataFixer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.util.GsonHelper;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;
import net.shadowmage.ancientwarfare.structure.building.PackWriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The trade lists of 1.12.2, all in one file under config/ancientwarfare/registry/npc, become one file each. */
final class LegacyTrades {
	static final String FILE = "faction_trade_lists.json";

	private final LegacyStates states;
	private final Path folder;
	private final boolean overwrite;
	private final Set<String> names = new HashSet<>();

	private LegacyTrades(LegacyStates states, Path folder, boolean overwrite) {
		this.states = states;
		this.folder = folder;
		this.overwrite = overwrite;
	}

	/** @return how many lists were written */
	static int convert(Path file, Path pack, String namespace, DataFixer fixer, boolean overwrite) throws IOException {
		LegacyTrades trades = new LegacyTrades(new LegacyStates(fixer), pack.resolve("data").resolve(namespace).resolve("aw_trades"), overwrite);
		try {
			JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			trades.lists(GsonHelper.getAsJsonArray(json, "defaults", new JsonArray()), "");
			for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(json, "faction_defaults", new JsonObject()).entrySet()) {
				trades.lists(e.getValue().getAsJsonArray(), e.getKey());
			}
		}
		catch (RuntimeException | CommandSyntaxException e) {
			throw new IOException(FILE + ": " + e.getMessage(), e);
		}
		PackWriter.meta(pack, "Trade lists: " + namespace);
		return trades.names.size();
	}

	private void lists(JsonArray lists, String faction) throws IOException, CommandSyntaxException {
		for (JsonElement element : lists) {
			JsonObject list = element.getAsJsonObject();
			String title = GsonHelper.getAsString(list, "name");
			String base = (faction.isEmpty() ? "" : LegacyConverter.cleanName(faction) + "/") + LegacyConverter.cleanName(title);
			String name = base;
			for (int i = 2; !names.add(name); i++) {
				name = base + "_" + i;
			}
			ListTag offers = new ListTag();
			for (JsonElement t : GsonHelper.getAsJsonArray(list, "trades")) {
				JsonObject trade = t.getAsJsonObject();
				CompoundTag offer = new CompoundTag();
				offer.put("inputItems", items(GsonHelper.getAsJsonArray(trade, "input")));
				offer.put("outputItems", items(GsonHelper.getAsJsonArray(trade, "output")));
				offer.putInt("maxAvailable", GsonHelper.getAsInt(trade, "max_trades"));
				offer.putInt("refillFrequency", GsonHelper.getAsInt(trade, "refill_frequency"));
				offers.add(offer);
			}
			CompoundTag tag = new CompoundTag();
			tag.put("tradeList", offers);
			Path file = folder.resolve(name + ".json");
			if (Files.exists(file) && !overwrite) {
				throw new IOException(name + ".json exists already");
			}
			PackWriter.text(file, TradeLists.json(title.isEmpty() ? name : title, faction, tag));
		}
	}

	private ListTag items(JsonArray items) throws CommandSyntaxException {
		ListTag out = new ListTag();
		for (JsonElement element : items) {
			JsonObject old = element.getAsJsonObject();
			CompoundTag item = new CompoundTag();
			item.putString("id", GsonHelper.getAsString(old, "name"));
			item.putByte("Count", (byte) GsonHelper.getAsInt(old, "count", 1));
			item.putShort("Damage", (short) GsonHelper.getAsInt(old, "data", 0));
			if (old.has("nbt")) {
				item.put("tag", TagParser.parseTag(GsonHelper.getAsString(old, "nbt")));
			}
			out.add(states.item(item));
		}
		return out;
	}
}
