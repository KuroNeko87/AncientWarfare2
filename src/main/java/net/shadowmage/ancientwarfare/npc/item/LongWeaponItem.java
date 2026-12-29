package net.shadowmage.ancientwarfare.npc.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraftforge.common.ForgeMod;

import javax.annotation.Nullable;
import java.util.UUID;
import java.util.function.Supplier;

/** Spears, halberds, lances and the like: damage, speed and reach as in 1.12.2. */
public class LongWeaponItem extends SwordItem {
	private static final UUID REACH = UUID.fromString("7f10172d-de69-49d7-81bd-9594286a6827");
	/** What a player reaches without a weapon. */
	private static final double NORMAL_REACH = 3.0D;

	private final double damage;
	private final double speed;
	private final double reach;
	@Nullable
	private final Supplier<MobEffect> effect;
	@Nullable
	private Multimap<Attribute, AttributeModifier> modifiers;

	public LongWeaponItem(Tier tier, double damage, double speed, double reach, @Nullable Supplier<MobEffect> effect, Properties properties) {
		super(tier, 0, 0.0F, properties);
		this.damage = tier.getAttackDamageBonus() + damage;
		this.speed = speed;
		this.reach = reach;
		this.effect = effect;
	}

	public double extraReach() {
		return Math.max(0.0D, reach - NORMAL_REACH);
	}

	/** Built late, because Forge's reach attribute does not exist yet when items are made. */
	@Override
	public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
		if (slot != EquipmentSlot.MAINHAND) {
			return ImmutableMultimap.of();
		}
		if (modifiers == null) {
			ImmutableMultimap.Builder<Attribute, AttributeModifier> b = ImmutableMultimap.builder();
			b.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", damage, AttributeModifier.Operation.ADDITION));
			b.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", speed, AttributeModifier.Operation.ADDITION));
			if (extraReach() > 0.0D) {
				b.put(ForgeMod.ENTITY_REACH.get(), new AttributeModifier(REACH, "Weapon reach", extraReach(), AttributeModifier.Operation.ADDITION));
			}
			modifiers = b.build();
		}
		return modifiers;
	}

	@Override
	public float getDamage() {
		return (float) damage;
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (effect != null) {
			target.addEffect(new MobEffectInstance(effect.get(), 100));
		}
		return super.hurtEnemy(stack, target, attacker);
	}
}
