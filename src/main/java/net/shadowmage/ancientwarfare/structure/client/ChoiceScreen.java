package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Picks one name out of many. A name that is not in the list, for example of a mod that is not installed, can be typed. */
public class ChoiceScreen extends ToolScreen {
	private static final int WIDTH = 300;
	private final Screen parent;
	private final List<String> ids;
	private final String current;
	private final Consumer<String> chosen;
	private EditBox search;

	public ChoiceScreen(Screen parent, Component title, List<String> ids, String current, Consumer<String> chosen) {
		super(title);
		this.parent = parent;
		this.ids = ids;
		this.current = current;
		this.chosen = chosen;
	}

	@Override
	protected void init() {
		super.init();
		int x = (width - WIDTH) / 2;
		search = field("builder.search", x, 22, WIDTH, search == null ? "" : search.getValue(), 200);
		BuildingChoices choices = addRenderableWidget(new BuildingChoices(minecraft, WIDTH, height, 50, height - 32, () -> ids, () -> current, this::take));
		choices.setLeftPos(x);
		search.setResponder(s -> choices.fill(s.trim().toLowerCase(Locale.ROOT)));
		choices.fill(search.getValue().trim().toLowerCase(Locale.ROOT));
		addRenderableWidget(Button.builder(text("settings.typed"), b -> take(search.getValue().trim())).bounds(x, height - 26, WIDTH / 2 - 2, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(x + WIDTH / 2 + 2, height - 26, WIDTH / 2 - 2, 20).build());
		setInitialFocus(search);
	}

	private void take(String id) {
		chosen.accept(id);
		onClose();
	}

	@Override
	public void tick() {
		search.tick();
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
