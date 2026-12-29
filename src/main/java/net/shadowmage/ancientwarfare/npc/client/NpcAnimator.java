package net.shadowmage.ancientwarfare.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraftforge.fml.ModList;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.npc.combat.WeaponSwing;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/** Where a combat mod may move the bodies of NPCs. Without one, the vanilla swing of the arm remains. Nothing here names a class of such a mod. */
public abstract class NpcAnimator {
	@Nullable
	private static NpcAnimator current;

	static void setup() {
		if (ModList.get().isLoaded("bettercombat") && ModList.get().isLoaded("playeranimator")) {
			guarded(() -> current = new KeyframeAnimator());
		}
	}

	public static void swing(WeaponSwing swing) {
		if (Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(swing.entity()) instanceof FactionNpc npc) {
			with(a -> a.start(npc, swing));
		}
	}

	/** Does nothing without a combat mod, and stops for good if that mod turns out to be an unknown version. */
	static void with(Consumer<NpcAnimator> what) {
		if (current != null) {
			guarded(() -> what.accept(current));
		}
	}

	private static void guarded(Runnable what) {
		try {
			what.run();
		} catch (LinkageError e) {
			current = null;
			AncientWarfareCore.LOG.warn("This version of Better Combat or playerAnimator is not known. NPCs are drawn without their animations", e);
		}
	}

	protected abstract void start(FactionNpc npc, WeaponSwing swing);

	/** First of all, once for each picture. */
	protected abstract void prepare(FactionNpc npc, float partial);

	/** Moves and turns the whole NPC. */
	protected abstract void body(PoseStack stack);

	protected abstract void pose(FactionNpc npc, PlayerModel<FactionNpc> model);

	/** Moves and turns the item in one hand. */
	protected abstract void heldItem(boolean left, PoseStack stack);
}
