package net.shadowmage.ancientwarfare.npc.trade;

import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Somebody who trades with one customer at a time. */
public interface Trader {
	Offers offers();

	/** @return whether something is to be had now that was not before, or the other way round */
	boolean restock(long now);

	/** @return how many times the offer was carried out */
	int trade(ServerPlayer customer, int offer, boolean repeat);

	@Nullable
	Player customer();

	void endTrade(Player customer);
}
