package net.shadowmage.ancientwarfare.automation.client;

import java.util.Set;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;
import net.shadowmage.ancientwarfare.automation.site.Store;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu;
import net.shadowmage.ancientwarfare.core.client.StationScreen;

import java.util.List;

/** The storage, the area seen from above, which side of the block leads where, and what else the kind of site lets one set. */
public class WorkSiteScreen extends StationScreen<WorkSiteMenu> {
	private enum Page { STORAGE, AREA, SIDES, SETTINGS }

	private static final int GRID = 128;
	private static final int GRID_X = 24;
	private static final int GRID_Y = 72;
	/** With shift, eight at once. */
	private static final Set<WorkSiteMenu.Request> REPEATED = Set.of(WorkSiteMenu.Request.MOVE, WorkSiteMenu.Request.LARGER, WorkSiteMenu.Request.SMALLER);
	private Page page = Page.STORAGE;
	private List<Store> sides = List.of();
	private List<WorkSiteBlockEntity.Setting> settings = List.of();

	public WorkSiteScreen(WorkSiteMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		if (menu.site != null && !menu.site.uses(Store.MAIN)) {
			page = Page.AREA;
		}
		imageWidth = 176;
		imageHeight = 216;
		inventoryLabelY = 122;
	}

	/** Size of a field on the screen: 8, or less so that the largest quarry fits. */
	private int cell() {
		BlockPos size = menu.site.max().subtract(menu.site.min());
		return Math.clamp(GRID / (Math.max(size.getX(), size.getZ()) + 1), 2, 8);
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfareautomation." + key, args);
	}

	/** Such as "crop_farm". */
	private String kind() {
		return menu.site == null ? "crop_farm" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(menu.site.getBlockState().getBlock()).getPath();
	}

	private void ask(WorkSiteMenu.Request what, int number) {
		PacketDistributor.sendToServer(new AWAutomationNetwork.SiteRequest(menu.containerId, what, number));
	}

	private void button(Component label, int x, int y, int w, WorkSiteMenu.Request what, int number) {
		addRenderableWidget(Button.builder(label, b -> {
			for (int i = hasShiftDown() && REPEATED.contains(what) ? 8 : 1; i > 0; i--) {
				ask(what, number);
			}
		}).bounds(leftPos + x, topPos + y, w, 14).build());
	}

	@Override
	protected void init() {
		super.init();
		menu.showSlots(page == Page.STORAGE);
		boolean four = menu.site != null && !menu.site.settings().isEmpty();
		int left = 7;
		for (Page p : Page.values()) {
			if (p == Page.SETTINGS && !four || p == Page.SIDES && menu.site != null && !menu.site.uses(Store.MAIN)) {
				continue;
			}
			int width = four ? switch (p) {
				case STORAGE -> 47;
				case AREA -> 31;
				case SIDES -> 35;
				case SETTINGS -> 49;
			} : 54;
			addRenderableWidget(Button.builder(text("page." + p.name().toLowerCase(java.util.Locale.ROOT)), b -> {
				if (p == Page.STORAGE && !menu.site.uses(Store.MAIN)) {
					ask(WorkSiteMenu.Request.BACK, 0);
					return;
				}
				page = p;
				rebuildWidgets();
			}).bounds(leftPos + left, topPos + 5, width - 1, 14).build()).active = p != page;
			left += width;
		}
		WorkSiteBlockEntity site = menu.site;
		if (site == null) {
			return;
		}
		if (page == Page.AREA) {
			Direction[] ways = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
			for (int i = 0; i < 4; i++) {
				button(text("move." + ways[i].getName()), 7 + i * 41, 24, 39, WorkSiteMenu.Request.MOVE, ways[i].get3DDataValue());
			}
			for (int i = 0; i < 2; i++) {
				button(text("smaller." + (i == 0 ? "x" : "z")), 7 + i * 82, 41, 39, WorkSiteMenu.Request.SMALLER, i);
				button(text("larger." + (i == 0 ? "x" : "z")), 48 + i * 82, 41, 39, WorkSiteMenu.Request.LARGER, i);
			}
		} else if (page == Page.SIDES) {
			sides = shownSides(site);
			for (Store.Side side : Store.Side.values()) {
				button(Component.translatable(site.store(side).key()), 84, 28 + side.ordinal() * 18, 84, WorkSiteMenu.Request.SIDE, side.ordinal());
			}
		} else if (page == Page.SETTINGS) {
			settings = site.settings();
			for (int i = 0; i < settings.size(); i++) {
				WorkSiteBlockEntity.Setting s = settings.get(i);
				if (s.counted()) {
					button(Component.literal("-"), 112, 28 + i * 18, 16, WorkSiteMenu.Request.SETTING, i * 2);
					button(Component.literal("+"), 152, 28 + i * 18, 16, WorkSiteMenu.Request.SETTING, i * 2 + 1);
				} else {
					button(s.value() != 0 ? CommonComponents.GUI_YES : CommonComponents.GUI_NO, 128, 28 + i * 18, 40, WorkSiteMenu.Request.SETTING, i * 2 + (s.value() != 0 ? 0 : 1));
				}
			}
		}
	}

	private static List<Store> shownSides(WorkSiteBlockEntity site) {
		return java.util.Arrays.stream(Store.Side.values()).map(site::store).toList();
	}

	@Override
	protected void containerTick() {
		if (menu.site != null && (page == Page.SIDES && !shownSides(menu.site).equals(sides) || page == Page.SETTINGS && !menu.site.settings().equals(settings))) {
			rebuildWidgets();
		}
	}

	/** The field of the area under the mouse, or -1. */
	private int field(double mouseX, double mouseY) {
		if (page != Page.AREA || menu.site == null || menu.site.min() == null || !menu.site.hasFields()) {
			return -1;
		}
		int x = (int) Math.floor((mouseX - leftPos - GRID_X) / cell());
		int z = (int) Math.floor((mouseY - topPos - GRID_Y) / cell());
		BlockPos size = menu.site.max().subtract(menu.site.min());
		return x >= 0 && z >= 0 && x <= size.getX() && z <= size.getZ() ? z * WorkSiteBlockEntity.ROW + x : -1;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		int field = field(x, y);
		if (field >= 0) {
			ask(WorkSiteMenu.Request.FIELD, field);
			return true;
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		if (page == Page.STORAGE) {
			super.renderBg(graphics, partial, mouseX, mouseY);
			return;
		}
		int x = leftPos, y = topPos, r = x + imageWidth, b = y + imageHeight;
		graphics.fill(x, y, r, b, 0xFF000000);
		graphics.fill(x + 1, y + 1, r - 1, b - 1, 0xFFC6C6C6);
		WorkSiteBlockEntity site = menu.site;
		if (page != Page.AREA || site == null || site.min() == null) {
			return;
		}
		int hovered = field(mouseX, mouseY);
		int cell = cell();
		int gap = cell > 3 ? 1 : 0;
		for (int z = 0; z <= site.max().getZ() - site.min().getZ(); z++) {
			for (int f = 0; f <= site.max().getX() - site.min().getX(); f++) {
				int field = site.hasFields() ? z * WorkSiteBlockEntity.ROW + f : 0;
				int fx = x + GRID_X + f * cell;
				int fy = y + GRID_Y + z * cell;
				graphics.fill(fx, fy, fx + cell - gap, fy + cell - gap, site.isOn(field) ? hovered == field ? 0xFF7FBF5F : 0xFF5F9F3F : hovered == field ? 0xFFA0A0A0 : 0xFF808080);
			}
		}
		int sx = x + GRID_X + (site.getBlockPos().getX() - site.min().getX()) * cell;
		int sy = y + GRID_Y + (site.getBlockPos().getZ() - site.min().getZ()) * cell;
		graphics.fill(sx, sy, sx + cell - gap, sy + cell - gap, 0xFF8B5A2B);
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		switch (page) {
			case STORAGE -> {
				graphics.drawString(font, text("storage"), 8, 22, TEXT, false);
				Component energy = text("energy", menu.energy());
				graphics.drawString(font, energy, imageWidth - 8 - font.width(energy), 22, TEXT, false);
				Component status = menu.site == null ? null : menu.site.describe(menu.status());
				if (status != null) {
					boolean below = menu.site.uses(Store.PLANTS); // then the places for plants and tools stand there
					graphics.drawString(font, status, below ? imageWidth - 8 - font.width(status) : 8, below ? inventoryLabelY : 90, TEXT, false);
				}
				if (menu.site == null || menu.site.uses(Store.PLANTS)) {
					graphics.drawString(font, text("plants." + kind()), 8, 90, TEXT, false);
				}
				if (menu.site == null || menu.site.uses(Store.TOOLS)) {
					graphics.drawString(font, text("tools." + kind()), 116, 90, TEXT, false);
				}
				graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
			}
			case AREA -> {
				if (menu.site != null && menu.site.min() != null) {
					BlockPos size = menu.site.max().subtract(menu.site.min());
					graphics.drawString(font, text("size", size.getX() + 1, size.getZ() + 1, menu.site.widest()), 8, 59, TEXT, false);
				}
			}
			case SETTINGS -> {
				for (int i = 0; i < settings.size(); i++) {
					WorkSiteBlockEntity.Setting s = settings.get(i);
					graphics.drawString(font, text("setting." + s.key()), 8, 31 + i * 18, TEXT, false);
					if (s.counted()) {
						String value = Integer.toString(s.value());
						graphics.drawString(font, value, 140 - font.width(value) / 2, 31 + i * 18, TEXT, false);
					}
				}
			}
			case SIDES -> {
				for (Store.Side side : Store.Side.values()) {
					graphics.drawString(font, Component.translatable(side.key()), 8, 31 + side.ordinal() * 18, TEXT, false);
				}
			}
		}
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		int field = field(mouseX, mouseY);
		if (field >= 0) {
			BlockPos p = menu.site.min().offset(field % WorkSiteBlockEntity.ROW, 0, field / WorkSiteBlockEntity.ROW);
			graphics.renderTooltip(font, text(menu.site.isOn(field) ? "field_on" : "field_off", p.getX(), p.getZ()), mouseX, mouseY);
		}
	}
}
