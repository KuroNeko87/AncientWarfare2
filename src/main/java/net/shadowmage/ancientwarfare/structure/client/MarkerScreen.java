package net.shadowmage.ancientwarfare.structure.client;

import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;
import net.shadowmage.ancientwarfare.structure.marker.MarkerKind;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

class MarkerScreen extends ToolScreen {
	private final BuildingMarkerBlockEntity marker;
	private MarkerKind kind;
	private EditBox id;
	private EditBox faction;
	private EditBox count;

	MarkerScreen(BuildingMarkerBlockEntity marker) {
		super(text("marker"));
		this.marker = marker;
		kind = marker.kind();
	}

	@Override
	protected void init() {
		super.init();
		int x = width / 2 - 120;
		addRenderableWidget(Button.builder(text("marker." + kind.getSerializedName()), b -> {
			kind = MarkerKind.values()[(kind.ordinal() + 1) % MarkerKind.values().length];
			rebuildWidgets();
		}).bounds(x, 30, 240, 20).build());
		id = field("marker.id." + kind.getSerializedName(), x, 58, 240, id == null ? marker.id() : id.getValue(), 256);
		faction = field("marker.faction", x, 90, 150, faction == null ? marker.faction() : faction.getValue(), 64);
		count = field("marker.count", x + 160, 90, 80, count == null ? String.valueOf(marker.count()) : count.getValue(), 2);
		count.setFilter(s -> s.chars().allMatch(Character::isDigit));
		count.setEditable(kind == MarkerKind.ENTITY || kind == MarkerKind.GUARD);
		faction.setEditable(kind != MarkerKind.ENCOUNTER);
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save()).bounds(x, 126, 118, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(x + 122, 126, 118, 20).build());
		setInitialFocus(id);
	}

	private void save() {
		int n = count.getValue().isEmpty() ? 1 : Integer.parseInt(count.getValue());
		PacketDistributor.sendToServer(new AWStructureNetwork.MarkerEdit(marker.getBlockPos(), kind, id.getValue().trim(), faction.getValue().trim(), n));
		onClose();
	}

	@Override
	public void tick() {
	}
}
