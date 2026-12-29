package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.ScannerAction;

import java.util.LinkedHashMap;
import java.util.Map;

/** Names a selected building, checks it and exports it as a datapack. */
class ScannerScreen extends ToolScreen {
	private static final String[] FLAGS = {"entities", "contents", "construction", "vanilla", "overwrite"};
	private final InteractionHand hand;
	private final ItemStack stack;
	private final Map<String, EditBox> fields = new LinkedHashMap<>();
	private final Map<String, Checkbox> flags = new LinkedHashMap<>();
	private CompoundTag settings;
	private Button validate;
	private Button export;

	ScannerScreen(InteractionHand hand, ItemStack stack) {
		super(text("scanner"));
		this.hand = hand;
		this.stack = stack;
		settings = StructureScannerItem.settings(stack).copy();
		if (!settings.contains("id")) {
			settings.putString("id", "mybuildings:");
			settings.putBoolean("entities", true);
		}
	}

	private int left() {
		return Math.max(6, width / 2 - 210);
	}

	private int column() {
		return Math.min(205, (width - 18) / 2);
	}

	@Override
	protected void init() {
		super.init();
		fields.clear();
		flags.clear();
		int x = left();
		int w = column();
		int y = 24;
		for (String key : new String[] {"id", "title", "author", "category", "faction"}) {
			fields.put(key, field("scanner." + key, x, y, w, settings.getString(key), key.equals("id") ? 160 : 64));
			y += 27;
		}
		for (String key : FLAGS) {
			Checkbox box = new Checkbox(x, y, w, 14, text("scanner." + key), settings.getBoolean(key)) {
				@Override
				public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
					graphics.renderOutline(getX(), getY() + 1, 11, 11, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFA0A0A0);
					if (selected()) {
						graphics.fill(getX() + 2, getY() + 3, getX() + 9, getY() + 10, 0xFF60D060);
					}
					graphics.drawString(font, getMessage(), getX() + 16, getY() + 3, 0xE0E0E0);
				}
			};
			box.setTooltip(Tooltip.create(text("scanner." + key + ".tip")));
			flags.put(key, addRenderableWidget(box));
			y += 14;
		}
		int right = x + w + 6;
		int bottom = Math.min(height - 24, 236);
		validate = addRenderableWidget(Button.builder(text("scanner.validate"), b -> send(ScannerAction.VALIDATE)).bounds(right, bottom, w / 2 - 2, 20).build());
		export = addRenderableWidget(Button.builder(text("scanner.export"), b -> send(ScannerAction.EXPORT)).bounds(right + w / 2 + 2, bottom, w / 2 - 2, 20).build());
		setInitialFocus(fields.get("id"));
	}

	private CompoundTag collect() {
		CompoundTag tag = new CompoundTag();
		fields.forEach((k, f) -> tag.putString(k, f.getValue().trim()));
		flags.forEach((k, f) -> tag.putBoolean(k, f.selected()));
		return tag;
	}

	private void send(int action) {
		AWStructureNetwork.CHANNEL.sendToServer(new ScannerAction(hand, collect(), action));
	}

	private boolean validId() {
		String id = fields.get("id").getValue().trim();
		return id.indexOf(':') > 0 && !id.endsWith(":") && ResourceLocation.tryParse(id) != null;
	}

	@Override
	public void tick() {
		fields.values().forEach(EditBox::tick);
		validate.active = export.active = validId();
		fields.get("id").setTextColor(validId() ? 0xE0E0E0 : 0xFF7070);
	}

	@Override
	public void resize(net.minecraft.client.Minecraft mc, int w, int h) {
		settings = collect();
		super.resize(mc, w, h);
	}

	@Override
	public void removed() {
		send(ScannerAction.SAVE);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		int right = left() + column() + 6;
		BlockPos from = StructureScannerItem.get(stack, StructureScannerItem.FROM);
		BlockPos to = StructureScannerItem.get(stack, StructureScannerItem.TO);
		if (from != null && to != null) {
			BoundingBox box = BoundingBox.fromCorners(from, to);
			graphics.drawString(font, text("scanner.size", box.getXSpan(), box.getYSpan(), box.getZSpan()), right, 24, 0xC0C0C0);
		}
		messages(graphics, StructureClient.messages(), right, 36, column(), Math.min(height - 24, 236) - 4);
	}
}
