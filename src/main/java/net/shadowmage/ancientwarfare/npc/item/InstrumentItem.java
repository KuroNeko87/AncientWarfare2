package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** For bards to hold. In the hand of a player it gives one note. */
public class InstrumentItem extends Item {
	private final Holder<SoundEvent> note;

	public InstrumentItem(Holder<SoundEvent> note, Properties properties) {
		super(properties);
		this.note = note;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), note.value(), SoundSource.PLAYERS, 2.0F, 1.0F);
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
	}
}
