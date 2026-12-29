package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Everything that was not placed exactly as recorded. Nothing may be dropped without an entry here. */
public final class PlacementReport {
	private final Map<Status, Map<String, Integer>> entries = new EnumMap<>(Status.class);
	private final Map<String, Integer> notes = new TreeMap<>();

	public void add(Status status, String type, String from, String to) {
		entries.computeIfAbsent(status, s -> new TreeMap<>()).merge(type + " " + from + (to.isEmpty() ? "" : " -> " + to), 1, Integer::sum);
	}

	/** Contents or details that were left out. */
	public void note(String text) {
		notes.merge(text, 1, Integer::sum);
	}

	public void addAll(PlacementReport other) {
		other.entries.forEach((status, list) -> list.forEach((text, n) -> entries.computeIfAbsent(status, s -> new TreeMap<>()).merge(text, n, Integer::sum)));
		other.notes.forEach((text, n) -> notes.merge(text, n, Integer::sum));
	}

	public int count(Status status) {
		return entries.getOrDefault(status, Map.of()).values().stream().mapToInt(Integer::intValue).sum();
	}

	public Map<String, Integer> entries(Status status) {
		return entries.getOrDefault(status, Map.of());
	}

	public Map<String, Integer> notes() {
		return notes;
	}

	public List<String> lines() {
		List<String> out = new ArrayList<>();
		entries.forEach((status, list) -> list.forEach((text, n) -> out.add(status + ": " + text + " (x" + n + ")")));
		notes.forEach((text, n) -> out.add("NOTE: " + text + " (x" + n + ")"));
		return out;
	}

	/** Everything that will not be there, without exception. */
	public List<Component> missing() {
		List<Component> out = new ArrayList<>();
		for (Status status : List.of(Status.UNRESOLVED, Status.PENDING, Status.REMOVED)) {
			entries(status).forEach((text, n) -> out.add(Component.translatable("message.ancientwarfarestructure.report." + status.name().toLowerCase(java.util.Locale.ROOT), text, n)
					.withStyle(status == Status.UNRESOLVED ? ChatFormatting.RED : ChatFormatting.YELLOW)));
		}
		return out;
	}

	/** Short chat form; problems first, at most {@code limit} lines. */
	public List<Component> chat(int limit) {
		List<Component> out = new ArrayList<>();
		for (Status status : List.of(Status.UNRESOLVED, Status.PENDING, Status.REMOVED, Status.FALLBACK, Status.REPLACED)) {
			ChatFormatting color = switch (status) {
				case UNRESOLVED -> ChatFormatting.RED;
				case PENDING, REMOVED -> ChatFormatting.YELLOW;
				default -> ChatFormatting.GRAY;
			};
			entries(status).forEach((text, n) -> out.add(Component.translatable("message.ancientwarfarestructure.report." + status.name().toLowerCase(java.util.Locale.ROOT), text, n)
					.withStyle(color)));
		}
		notes.forEach((text, n) -> out.add(Component.translatable("message.ancientwarfarestructure.report.note", text, n).withStyle(ChatFormatting.YELLOW)));
		if (out.size() > limit) {
			int hidden = out.size() - limit;
			List<Component> cut = new ArrayList<>(out.subList(0, limit));
			cut.add(Component.translatable("message.ancientwarfarestructure.report.more", hidden).withStyle(ChatFormatting.GRAY));
			return cut;
		}
		return out;
	}
}
