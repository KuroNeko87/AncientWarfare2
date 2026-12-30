package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/** Spears, halberds, lances and the like: damage, speed and reach as in 1.12.2. */
public class LongWeaponItem extends SwordItem {
	private static final ResourceLocation REACH = AncientWarfareNpc.id("weapon_reach");
	/** What a player reaches without a weapon. */
	private static final double NORMAL_REACH = 3.0D;

	private final double reach;
	@Nullable
	private final Consumer<LivingEntity> onHit;

	public LongWeaponItem(Tier tier, double damage, double speed, double reach, @Nullable Consumer<LivingEntity> onHit, Properties properties) {
		super(tier, properties.attributes(attributes(tier.getAttackDamageBonus() + damage, speed, reach)));
		this.reach = reach;
		this.onHit = onHit;
	}

	private static ItemAttributeModifiers attributes(double damage, double speed, double reach) {
		ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		if (reach > NORMAL_REACH) {
			b.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(REACH, reach - NORMAL_REACH, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		}
		return b.build();
	}

	/** As recorded in 1.12.2: a player reaches this far. */
	public double reach() {
		return reach;
	}

	public double extraReach() {
		return Math.max(0.0D, reach - NORMAL_REACH);
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (onHit != null) {
			onHit.accept(target);
		}
		return super.hurtEnemy(stack, target, attacker);
	}
}
