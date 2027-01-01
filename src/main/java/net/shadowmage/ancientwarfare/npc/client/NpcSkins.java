package net.shadowmage.ancientwarfare.npc.client;

import javax.annotation.Nullable;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.Minecraft;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * assets/ancientwarfarenpc/npc_skins.json lists the skins of each kind of NPC, such as "empire.soldier". Resource packs add to it with a file of
 * the same name; their entries replace those of the same kind.
 */
public class NpcSkins extends SimplePreparableReloadListener<Map<String, List<ResourceLocation>>> {
	private static final ResourceLocation LIST = ResourceLocation.fromNamespaceAndPath(AncientWarfareNpc.MOD_ID, "npc_skins.json");
	private static final ResourceLocation DEFAULT = texture("npc_default");
	private static Map<String, List<ResourceLocation>> skins = Map.of();

	private static ResourceLocation texture(String name) {
		return ResourceLocation.fromNamespaceAndPath(AncientWarfareNpc.MOD_ID, "textures/entity/npc/" + name + ".png");
	}

	@Override
	protected Map<String, List<ResourceLocation>> prepare(ResourceManager manager, ProfilerFiller profiler) {
		Map<String, List<ResourceLocation>> out = new HashMap<>();
		for (Resource file : manager.getResourceStack(LIST)) {
			try (Reader reader = file.openAsReader()) {
				JsonObject json = GsonHelper.parse(reader);
				for (Map.Entry<String, JsonElement> e : json.entrySet()) {
					List<ResourceLocation> list = new ArrayList<>();
					e.getValue().getAsJsonArray().forEach(n -> list.add(n.getAsString().contains(":") ? ResourceLocation.parse(n.getAsString()) : texture(n.getAsString())));
					out.put(e.getKey(), list);
				}
			}
			catch (IOException | RuntimeException e) {
				AncientWarfareCore.LOG.error("NPC skins from {} cannot be read", file.sourcePackId(), e);
			}
		}
		return out;
	}

	@Override
	protected void apply(Map<String, List<ResourceLocation>> loaded, ResourceManager manager, ProfilerFiller profiler) {
		skins = loaded;
	}

	/** In the list to choose from: whatever fits what the NPC does. */
	static final String USUAL = "-";

	/** Every skin as "kind/name", for the list to choose from. */
	static List<String> all() {
		List<String> out = new ArrayList<>();
		skins.forEach((kind, list) -> list.forEach(t -> out.add(kind + "/" + t.getPath().substring(t.getPath().lastIndexOf('/') + 1).replace(".png", ""))));
		out.sort(null);
		return out;
	}

	/** Always the same one for the same NPC. */
	private static ResourceLocation pick(String kind, Npc npc) {
		List<ResourceLocation> list = skins.getOrDefault(kind, List.of());
		return list.isEmpty() ? DEFAULT : list.get((int) Math.floorMod(npc.getUUID().getLeastSignificantBits(), (long) list.size()));
	}

	/** What is known about the players whose names somebody has given to an NPC. Asked for once, as for the heads of players; until the answer is there, and without one, the usual skin stays. */
	private static final Map<String, Supplier<PlayerSkin>> PLAYERS = new ConcurrentHashMap<>();

	@Nullable
	private static PlayerSkin player(CompoundTag set) {
		String name = set.getString("playerName");
		if (!set.getString("skinTypeSelected").equals("player") || !net.minecraft.util.StringUtil.isValidPlayerName(name) || name.isEmpty()) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		PlayerInfo here = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(name);
		if (here != null) {
			return here.getSkin();
		}
		return PLAYERS.computeIfAbsent(name.toLowerCase(Locale.ROOT), n -> {
			AtomicReference<PlayerSkin> found = new AtomicReference<>();
			SkullBlockEntity.fetchGameProfile(n).thenAcceptAsync(profile -> profile.ifPresent(p -> mc.getSkinManager().getOrLoad(p).thenAccept(found::set)), mc);
			return found::get;
		}).get();
	}

	static ResourceLocation of(Npc npc) {
		CompoundTag set = npc.skin();
		PlayerSkin player = player(set);
		if (player != null) {
			return player.texture();
		}
		if (set.getString("skinTypeSelected").equals("npc_type")) {
			String one = set.getString("npcTypeSkin");
			if (set.contains("random") && !set.getBoolean("random") && !one.isEmpty()) {
				String name = one.substring(one.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT).replaceAll("^.*:", "").replace(".png", "").replaceAll("[^a-z0-9_.-]", "_");
				ResourceLocation texture = texture(name);
				if (Minecraft.getInstance().getResourceManager().getResource(texture).isPresent()) {
					return texture;
				}
			}
			return pick(set.getString("npcTypeName"), npc);
		}
		return pick(npc.skinKind(), npc);
	}

	static boolean slim(Npc npc) {
		PlayerSkin player = npc.skin().contains("isAlexModel") ? null : player(npc.skin());
		return player == null ? npc.slim() : player.model() == PlayerSkin.Model.SLIM;
	}
}
