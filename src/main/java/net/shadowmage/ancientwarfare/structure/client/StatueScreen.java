package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.shadowmage.ancientwarfare.structure.block.StatueBlockEntity;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import javax.annotation.Nullable;
import java.util.List;

/** Poses a statue. It stands beside the form and follows every change at once; only Done keeps it. */
class StatueScreen extends SettingsScreen {
	private static final String[] AXES = {"X", "Y", "Z"};
	private final CompoundTag original;
	private String part = "";
	private boolean keep;

	StatueScreen(BlockSettings settings) {
		super("statue", settings);
		original = settings.tag().copy();
	}

	@Override
	int formWidth() {
		return 202;
	}

	@Override
	int left() {
		return 6;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		graphics.fill(0, 0, formWidth() + 18, height, 0xA0000000);
	}

	@Nullable
	private StatueBlockEntity statue() {
		return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(settings.pos()) instanceof StatueBlockEntity s ? s : null;
	}

	/** The parts this creature has; none before it was drawn or if it cannot be posed. */
	private List<String> partNames() {
		StatueBlockEntity statue = statue();
		EntityModel<?> model = statue == null ? null : StatueRenderer.model(statue);
		return model == null ? List.of() : List.copyOf(StatueRenderer.parts(model).keySet());
	}

	private CompoundTag transform(String name) {
		ListTag parts = list(tag, "partTransforms");
		for (int i = 0; i < parts.size(); i++) {
			if (parts.getCompound(i).getString("name").equals(name)) {
				return child(parts.getCompound(i), "transform");
			}
		}
		CompoundTag added = new CompoundTag();
		added.putString("name", name);
		parts.add(added);
		return child(added, "transform");
	}

	private void axes(String key, CompoundTag in, String name, float shown, float step) {
		caption(0, key);
		for (int i = 0; i < 3; i++) {
			String axis = name + AXES[i];
			decimal(46 + i * 53, 50, in.getFloat(axis) * shown, step, v -> in.putFloat(axis, v / shown));
		}
		next(18);
	}

	@Override
	void form() {
		show(tag);
		String creature = String.valueOf(StatueBlockEntity.creature(tag.getString("statueEntityName")));
		choice(0, 202, "spawner.creature", "settings.choose", creature, SpawnerScreen.creatures(), id -> tag.putString("statueEntityName", id));
		next(20);
		caption(68, Component.literal("X"));
		caption(121, Component.literal("Y"));
		caption(174, Component.literal("Z"));
		next(12);
		CompoundTag whole = child(tag, "overallTransform");
		axes("statue.offset", whole, "offset", 1.0F, 0.0625F);
		axes("statue.rotation", whole, "rotation", 1.0F, 5.0F);
		caption(0, "statue.scale");
		decimal(46, 50, StatueBlockEntity.scale(whole), 0.1F, v -> whole.putFloat("scale", v <= 0.0F ? 1.0F : v));
		next(24);
		List<String> names = partNames();
		if (names.isEmpty()) {
			caption(0, "statue.no_parts");
			next(14);
			return;
		}
		if (!names.contains(part)) {
			part = names.get(0);
		}
		button(0, 18, Component.literal("<"), () -> turn(names, -1));
		button(20, 162, Component.literal(part), () -> turn(names, 1));
		button(184, 18, Component.literal(">"), () -> turn(names, 1));
		next(20);
		CompoundTag of = transform(part);
		axes("statue.offset", of, "offset", 1.0F, 0.0625F);
		axes("statue.rotation", of, "rotation", (float) (180.0D / Math.PI), 5.0F);
	}

	private void turn(List<String> names, int by) {
		part = names.get(Math.floorMod(names.indexOf(part) + by, names.size()));
		rebuildWidgets();
	}

	private void show(CompoundTag pose) {
		StatueBlockEntity statue = statue();
		if (statue != null) {
			statue.show(pose);
		}
	}

	@Override
	void save() {
		keep = true;
		super.save();
	}

	@Override
	public void removed() {
		if (!keep && !(minecraft.screen instanceof ChoiceScreen)) {
			show(original);
		}
	}
}
