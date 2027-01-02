package net.shadowmage.ancientwarfare.gametest;

import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.core.blockentity.StationBlockEntity;
import net.shadowmage.ancientwarfare.core.client.EngineeringStationScreen;
import net.shadowmage.ancientwarfare.core.client.ResearchStationScreen;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;
import net.shadowmage.ancientwarfare.core.menu.ResearchStationMenu;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.ResearchData;
import org.slf4j.Logger;

/** Unattended client check, only active with -Psmoke: opens both benches, uses JEI, saves screenshots, quits. */
@EventBusSubscriber(modid = "ancientwarfare", value = Dist.CLIENT)
public class ClientSmoke {
	private static final Logger LOG = LogUtils.getLogger();
	private static final boolean ENABLED = !System.getProperty("aw.smoke", "").isEmpty();
	private static final ResourceLocation INVENTION = ResourceLocation.fromNamespaceAndPath("ancientwarfare", "invention"), ENGINEERING = ResourceLocation.fromNamespaceAndPath("ancientwarfare", "engineering");
	private static boolean started;
	private static int tick;
	private static boolean built;
	private static int builtAt;
	private static boolean furnished;
	private static boolean exampled;
	private static int exampledAt;
	private static int furnishedAt;
	private static boolean traded;
	private static int tradedAt;
	private static boolean set;
	private static boolean hired;
	private static int setAt;
	private static int hiredAt;
	private static boolean driven;
	private static int drivenAt;
	private static boolean fought;
	private static int foughtAt;
	private static boolean rode;
	private static int rodeAt;

	@SubscribeEvent
	public static void clientTick(ClientTickEvent.Post event) {
		if (!ENABLED) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		mc.setWindowActive(false); // or the game would catch the mouse of whoever works on this computer meanwhile
		if (mc.mouseHandler.isMouseGrabbed()) {
			mc.mouseHandler.releaseMouse();
		}
		if (!started && mc.screen instanceof TitleScreen) {
			started = true;
			mc.options.pauseOnLostFocus = false;
			mc.options.menuBackgroundBlurriness().set(0); // the software renderer of test machines can lock up in it
			mc.createWorldOpenFlows().createFreshLevel("aw_smoke_" + System.currentTimeMillis(),
					new LevelSettings("aw_smoke", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
					new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
			return;
		}
		if (mc.isRunning() && mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen lost) { // nothing more will come, and nobody is there to click
			LOG.error("AW SMOKE FAIL disconnected at tick {}: {}", tick, lost.getNarrationMessage().getString().replace('\n', ' '));
			mc.stop();
			return;
		}
		if (mc.player == null || mc.level == null) {
			return;
		}
		int now = mc.getSingleplayerServer().getTickCount();
		if (now == serverTick) { // a slow window makes up for lost ticks all at once, and the server could not follow
			return;
		}
		serverTick = now;
		if (awaited != null) {
			if (System.currentTimeMillis() < deadline && !awaited.getAsBoolean()) {
				return;
			}
			awaited = null;
		}
		try {
			step(mc, ++tick);
		}
		catch (Throwable t) {
			LOG.error("AW SMOKE FAIL at tick {}", tick, t);
			mc.stop();
		}
	}

	private static int serverTick;
	private static java.util.function.BooleanSupplier awaited;
	private static long deadline;

	/** The next step comes when this is so, or after ten seconds. */
	static void await(java.util.function.BooleanSupplier what) {
		awaited = what;
		deadline = System.currentTimeMillis() + 10_000L;
	}

	/** Closes the window and waits until the server knows. It does not ask which window was closed, so one that is opened before would be closed there and not here. */
	static void close(Minecraft mc) {
		mc.screen.onClose();
		ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
		for (int i = 0; i < 500 && player.containerMenu != player.inventoryMenu; i++) {
			try {
				Thread.sleep(10L);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}

	static void check(boolean ok, String what) {
		LOG.info("AW SMOKE {} {}", ok ? "ok  " : "FAIL", what);
	}

	static void shot(Minecraft mc, String name) {
		Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
	}

	static java.util.List<String> withoutModel(Minecraft mc) {
		var manager = mc.getModelManager();
		java.util.List<String> out = new java.util.ArrayList<>();
		net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream().filter(b -> ours(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b))).flatMap(b -> b.getStateDefinition().getPossibleStates().stream())
				.filter(s -> broken(manager.getMissingModel(), manager.getBlockModelShaper().getBlockModel(s), s)).forEach(s -> out.add(s.toString()));
		net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(i -> ours(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i)))
				.filter(i -> broken(manager.getMissingModel(), mc.getItemRenderer().getItemModelShaper().getItemModel(i), null)).forEach(i -> out.add(i.toString()));
		return out;
	}

	/** No model, or one with a texture that is not there. */
	@SuppressWarnings("deprecation")
	private static boolean broken(net.minecraft.client.resources.model.BakedModel missing, net.minecraft.client.resources.model.BakedModel model, net.minecraft.world.level.block.state.BlockState state) {
		if (model == null || model == missing) {
			return true;
		}
		var random = net.minecraft.util.RandomSource.create(1L);
		var quads = new java.util.ArrayList<>(model.getQuads(state, null, random));
		for (var side : net.minecraft.core.Direction.values()) {
			quads.addAll(model.getQuads(state, side, random));
		}
		return quads.stream().anyMatch(q -> q.getSprite().contents().name().getPath().equals("missingno")) || model.getParticleIcon().contents().name().getPath().equals("missingno");
	}

	private static boolean ours(ResourceLocation id) {
		return id.getNamespace().startsWith("ancientwarfare");
	}

	static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
		mc.getSingleplayerServer().execute(() -> action.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0)));
	}

	private static void open(ServerPlayer player, BlockPos pos) {
		player.openMenu((MenuProvider) player.level().getBlockEntity(pos), pos);
	}

	private static BlockPos at(ServerPlayer player, int dx) {return player.blockPosition().offset(dx, 0, 2);}

	private static void step(Minecraft mc, int t) {
		if ("combat".equals(System.getProperty("aw.smoke"))) { // -Psmoke=combat: only the fighting
			if (t > 100 && CombatSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("town".equals(System.getProperty("aw.smoke"))) { // -Psmoke=town: only a town
			if (t > 100 && TownSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("books".equals(System.getProperty("aw.smoke"))) { // -Psmoke=books: only the manual and the research book
			if (t > 100 && BookSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("jade".equals(System.getProperty("aw.smoke"))) { // -Psmoke=jade -PwithJars=...: what Jade shows
			if (t > 100 && JadeSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("money".equals(System.getProperty("aw.smoke"))) { // -Psmoke=money -PwithJars=...: a trader who takes the money of another mod
			if (t > 100 && MoneySmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("trade".equals(System.getProperty("aw.smoke"))) { // -Psmoke=trade: only trade and property
			if (t > 100 && TradeSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("settings".equals(System.getProperty("aw.smoke"))) { // -Psmoke=settings: only the settings screens
			if (t > 100 && SettingsSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("vehicles".equals(System.getProperty("aw.smoke"))) { // -Psmoke=vehicles: only siege engines
			if (t > 100 && VehicleSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("machines".equals(System.getProperty("aw.smoke"))) { // -Psmoke=machines: only torque and storage
			if (t > 100 && MachineSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		if ("people".equals(System.getProperty("aw.smoke"))) { // -Psmoke=people: only hired people
			if (t > 100 && HiredSmoke.step(mc, t - 100)) {
				LOG.info("AW SMOKE DONE");
				mc.stop();
			}
			return;
		}
		boolean jei = ModList.get().isLoaded("jei");
		switch (t) {
			case 60 -> server(mc, p -> {
				ServerLevel level = p.serverLevel();
				level.setBlockAndUpdate(at(p, -1), AWCoreRegistries.RESEARCH_STATION.get().defaultBlockState());
				level.setBlockAndUpdate(at(p, 1), AWCoreRegistries.ENGINEERING_STATION.get().defaultBlockState());
				for (int dx : new int[] {-1, 1}) {
					ItemStack book = new ItemStack(AWCoreRegistries.RESEARCH_BOOK.get());
					ResearchBookItem.bind(book, p);
					((StationBlockEntity) level.getBlockEntity(at(p, dx))).book.setStackInSlot(0, book);
				}
				AWCoreRegistries.HAMMERS.values().forEach(i -> p.getInventory().add(new ItemStack(i.get())));
				AWCoreRegistries.QUILLS.values().forEach(i -> p.getInventory().add(new ItemStack(i.get())));
				p.getInventory().add(new ItemStack(Items.STICK, 30));
				p.getInventory().add(new ItemStack(Items.STRING, 10));
				p.getInventory().add(new ItemStack(Items.CHARCOAL, 10));
				p.getInventory().add(new ItemStack(Items.TORCH, 10));
				p.getInventory().add(new ItemStack(Items.IRON_INGOT, 10));
				p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.position().add(0, 0.5, 2));
			});
			case 100 -> shot(mc, "1_blocks");
			case 105 -> {
				check(ClientResearch.goals().size() == 30, "client received 30 research goals");
				server(mc, p -> open(p, at(p, -1)));
			}
			case 120 -> {
				check(mc.screen instanceof ResearchStationScreen, "Research Bench screen opened");
				ResearchStationMenu menu = (ResearchStationMenu) mc.player.containerMenu;
				for (int slot = 10; slot < 46; slot++) {
					ItemStack stack = menu.getSlot(slot).getItem();
					if (stack.is(Items.STICK) || stack.is(Items.STRING) || stack.is(Items.CHARCOAL) || stack.is(Items.TORCH)) {
						mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, mc.player);
					}
				}
				PacketDistributor.sendToServer(new AWNetwork.ChangeQueue(menu.containerId, INVENTION, true));
				PacketDistributor.sendToServer(new AWNetwork.ChangeQueue(menu.containerId, ENGINEERING, true));
				mc.gameMode.handleInventoryButtonClick(menu.containerId, ResearchStationMenu.BUTTON_ADJACENT);
			}
			case 240 -> {
				ResearchStationMenu menu = (ResearchStationMenu) mc.player.containerMenu;
				check(INVENTION.equals(ClientResearch.entry(mc.player.getUUID()).current()), "queued research started from the screen");
				check(menu.progressPermille() > 0 && menu.progressPermille() < 1000, "progress bar moves: " + menu.progressPermille());
				check(menu.useAdjacent(), "adjacent inventory button works");
				shot(mc, "2_research");
			}
			case 380 -> {
				check(ClientResearch.entry(mc.player.getUUID()).completed().contains(INVENTION), "research finished while the screen was open");
				close(mc);
				server(mc, p -> open(p, at(p, 1)));
			}
			case 400 -> {
				check(mc.screen instanceof EngineeringStationScreen, "Engineering Bench screen opened");
				if (jei) {
					check(!JeiSmoke.transfer(mc), "JEI refuses a locked recipe");
				}
				server(mc, p -> {
					ResearchData.get(p.server).complete(p.server, p.getUUID(), ENGINEERING);
					p.getInventory().add(new ItemStack(Items.STICK, 6));
				});
			}
			case 420 -> {
				if (jei) {
					check(JeiSmoke.transfer(mc), "JEI transfers an unlocked recipe");
				}
			}
			case 440 -> {
				if (jei) {
					check(mc.player.containerMenu.getSlot(EngineeringStationMenu.RESULT).getItem().is(AWCoreRegistries.HAMMERS.get("iron").get()), "transferred recipe shows its result");
				}
				shot(mc, "3_engineering");
			}
			case 445 -> {
				if (jei) {
					JeiSmoke.show();
				}
			}
			case 465 -> shot(mc, "4_jei");
			case 480 -> {
				mc.setScreen(null);
				BuildingSmoke.reset();
			}
			default -> {
				if (t > 480 && !built) {
					built = BuildingSmoke.step(mc, t - 480);
					builtAt = t;
				} else if (t > 480 && !furnished) {
					furnished = FurnitureSmoke.step(mc, t - builtAt);
					furnishedAt = t;
				} else if (t > 480 && !exampled) {
					exampled = ExamplesSmoke.step(mc, t - furnishedAt);
					exampledAt = t;
				} else if (t > 480 && !traded) {
					traded = TradeSmoke.step(mc, t - exampledAt);
					tradedAt = t;
				} else if (t > 480 && !set) {
					set = SettingsSmoke.step(mc, t - tradedAt);
					setAt = t;
				} else if (t > 480 && !hired) {
					hired = HiredSmoke.step(mc, t - setAt);
					hiredAt = t;
				} else if (t > 480 && !driven) {
					driven = MachineSmoke.step(mc, t - hiredAt);
					drivenAt = t;
				} else if (t > 480 && !fought) {
					fought = CombatSmoke.step(mc, t - drivenAt);
					foughtAt = t;
				} else if (t > 480 && !rode) {
					rode = VehicleSmoke.step(mc, t - foughtAt);
					rodeAt = t;
				} else if (t > 480 && TownSmoke.step(mc, t - rodeAt)) {
					LOG.info("AW SMOKE DONE");
					mc.stop();
				}
			}
		}
	}
}
