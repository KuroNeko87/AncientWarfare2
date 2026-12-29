package net.shadowmage.ancientwarfare.structure.legacy;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A 1.12.2 .aws template, read as it is. Nothing is interpreted here. */
public record AwsTemplate(String name, Vec3i size, Vec3i offset, List<String> mods, Map<String, String> validation, short[] data, Map<Integer, Rule> blocks,
		List<Rule> entities, List<String> problems) {
	private static final long MAX_BLOCKS = 32_000_000;

	public record Rule(int number, String plugin, CompoundTag tag) {}

	public static AwsTemplate parse(byte[] bytes) throws IOException {
		String text;
		try {
			text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
		}
		catch (CharacterCodingException e) {
			text = new String(bytes, StandardCharsets.ISO_8859_1); // written on a Windows machine with its own encoding
		}
		Map<String, String> header = new HashMap<>();
		Map<String, String> validation = new LinkedHashMap<>();
		Map<Integer, Rule> blocks = new HashMap<>();
		List<Rule> entities = new ArrayList<>();
		List<String> problems = new ArrayList<>();
		Vec3i size = null;
		short[] data = null;
		String[] lines = text.split("\\r?\\n");
		for (int i = 0; i < lines.length; i++) {
			String line = lines[i].trim();
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}
			String section = line.substring(0, Math.max(0, line.indexOf(':')));
			if (section.isEmpty()) {
				continue;
			}
			String first = line.substring(section.length() + 1).trim();
			List<String> body = new ArrayList<>();
			while (++i < lines.length && !lines[i].trim().startsWith(":end" + section)) {
				body.add(lines[i].trim());
			}
			switch (section) {
				case "header" -> {
					keys(body, header);
					size = vec(header, "size");
					long volume = (long) size.getX() * size.getY() * size.getZ();
					if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1 || volume > MAX_BLOCKS) {
						throw new IOException("unusable size " + size.toShortString());
					}
					data = new short[(int) volume];
				}
				case "validation" -> keys(body, validation);
				case "layer" -> {
					if (data == null) {
						throw new IOException("layer before header");
					}
					layer(first, body, size, data, problems);
				}
				case "rule", "entity" -> rule(body, section.equals("rule") ? blocks : null, entities, problems);
				default -> problems.add("unknown section " + section);
			}
		}
		if (data == null) {
			throw new IOException("no header");
		}
		List<String> mods = Arrays.stream(header.getOrDefault("mods", "").split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
		return new AwsTemplate(header.getOrDefault("name", ""), size, vec(header, "offset"), mods, validation, data, blocks, entities, problems);
	}

	public short ruleAt(int x, int y, int z) {
		return data[(y * size.getZ() + z) * size.getX() + x];
	}

	private static void keys(List<String> body, Map<String, String> into) {
		for (String line : body) {
			int at = line.indexOf('=');
			if (at > 0) {
				into.put(line.substring(0, at), line.substring(at + 1).trim());
			}
		}
	}

	private static Vec3i vec(Map<String, String> header, String key) throws IOException {
		String[] parts = header.getOrDefault(key, "").split(",");
		try {
			return new Vec3i(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()), Integer.parseInt(parts[2].trim()));
		}
		catch (RuntimeException e) {
			throw new IOException("bad or missing " + key);
		}
	}

	private static void rule(List<String> body, Map<Integer, Rule> blocks, List<Rule> entities, List<String> problems) {
		Map<String, String> keys = new HashMap<>();
		int at = body.indexOf("data:");
		keys(at < 0 ? body : body.subList(0, at), keys);
		String plugin = keys.getOrDefault("plugin", "");
		int number = -1;
		try {
			number = Integer.parseInt(keys.getOrDefault("number", "-1"));
			String json = at < 0 ? "" : String.join("\n", body.subList(at + 1, Math.max(at + 1, body.lastIndexOf(":enddata"))));
			if (!json.startsWith("JSON:")) {
				problems.add("rule " + number + " (" + plugin + ") uses the pre-2.0 format");
				return;
			}
			Rule rule = new Rule(number, plugin, TagParser.parseTag(json.substring(5)));
			if (blocks != null) {
				blocks.put(number, rule);
			} else {
				entities.add(rule);
			}
		}
		catch (CommandSyntaxException | NumberFormatException e) {
			problems.add("rule " + number + " (" + plugin + ") cannot be read: " + e.getMessage());
		}
	}

	private static void layer(String range, List<String> rows, Vec3i size, short[] data, List<String> problems) {
		String[] ends = range.split("-");
		int from = Integer.parseInt(ends[0].trim());
		int to = ends.length > 1 ? Integer.parseInt(ends[1].trim()) : from;
		int z = 0;
		for (String row : rows) {
			if (row.isEmpty() || row.startsWith("#")) {
				continue;
			}
			int repeat = 1;
			int x = row.indexOf('x');
			if (x > 0) {
				repeat = Integer.parseInt(row.substring(0, x).trim());
				row = row.substring(x + 1);
			}
			short[] cells = new short[size.getX()];
			int n = 0;
			for (String part : row.split(",")) {
				int bar = part.indexOf('|');
				short id = Short.parseShort((bar < 0 ? part : part.substring(0, bar)).trim());
				int times = bar < 0 ? 1 : Integer.parseInt(part.substring(bar + 1).trim());
				for (int i = 0; i < times && n < cells.length; i++) {
					cells[n++] = id;
				}
			}
			for (int r = 0; r < repeat; r++, z++) {
				for (int y = from; y <= to; y++) {
					if (z >= size.getZ() || y >= size.getY()) {
						problems.add("layer " + y + " is larger than the size in the header");
						return;
					}
					System.arraycopy(cells, 0, data, (y * size.getZ() + z) * size.getX(), cells.length);
				}
			}
		}
	}
}
