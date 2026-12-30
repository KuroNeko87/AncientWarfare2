package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** Throws its victims back and breaks through shields, as in 1.12.2. */
public class ClubItem extends LongWeaponItem {
	private static final double SHOVE = 0.6D;

	public ClubItem(Tier tier, double damage, double speed, double reach, Properties properties) {
		super(tier, damage, speed, reach, ClubItem::shove, properties);
	}

	/** Further the way the blow already sent them. */
	private static void shove(LivingEntity target) {
		Vec3 way = target.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D).normalize().scale(SHOVE);
		target.push(way.x, 0.1D, way.z);
	}

	@Override
	public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
		return true;
	}

	@Override
	public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
		return !enchantment.is(Enchantments.KNOCKBACK) && super.supportsEnchantment(stack, enchantment);
	}
}
