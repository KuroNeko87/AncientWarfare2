// SPDX-License-Identifier: GPL-3.0-only
package net.shadowmage.ancientwarfare.npc.combat;

import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.core.Holder;
import com.google.common.collect.Multimap;
import com.google.common.collect.HashMultimap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.item.LongWeaponItem;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Hitting with a weapon in the hand. Weapons that a combat mod knows are swung as it says: wind-up, then everything the
 * swing touches is hit. Others hit their target at once, with the reach of 1.12.2. The pace is the weapon's either way.
 * After MeleeAction of Bannerhost 0.2.2 by KuroNeko87. Everything is decided on the server; clients only learn which swing to play.
 */
public final class MeleeAction {
	private static final ResourceLocation SWING = AncientWarfareNpc.id("swing");
	private static final double REACH = 2.5D;

	/** The last blow, for tests. */
	public record Report(@Nullable String animation, int interval, int windup, boolean offHand, List<LivingEntity> hit) {}

	private final Npc npc;
	@Nullable
	public Report last;
	public int blows;
	private int combo;
	private int untilNext;
	private int untilStrike;
	private int interval;
	private int windup;
	private boolean offHand;
	private WeaponProfile profile;
	private WeaponProfile.Swing swing;
	@Nullable
	private LivingEntity enemy;

	public MeleeAction(Npc npc) {
		this.npc = npc;
	}

	/** From the middle of the NPC to the middle of the target; what counts for weapons without a profile and for walking up to somebody. */
	public double reach(LivingEntity target) {
		double reach = npc.getMainHandItem().getItem() instanceof LongWeaponItem weapon ? Math.max(REACH, weapon.reach() - 1.0D) : REACH;
		return Math.max(0.5D, npc.getBbWidth() / 2.0D + target.getBbWidth() / 2.0D + reach + AWNpcConfig.MELEE_REACH.get());
	}

	public boolean inReach(LivingEntity target) {
		WeaponProfile known = WeaponProfiles.of(npc.getMainHandItem());
		return (known != null ? gap(target) <= range(known) : npc.distanceToSqr(target) <= reach(target) * reach(target)) && npc.getSensing().hasLineOfSight(target);
	}

	private static double range(WeaponProfile p) {
		return Math.max(0.5D, p.range() + AWNpcConfig.MELEE_REACH.get());
	}

	/** Call every tick while there is somebody to fight. */
	public void tick(LivingEntity target, boolean inReach) {
		if (untilNext > 0) {
			untilNext--;
		}
		if (untilStrike > 0) {
			if (enemy != null && enemy.isAlive()) {
				face(enemy);
			}
			if (--untilStrike == 0) {
				sweep();
			}
		} else if (untilNext == 0 && inReach) {
			begin(target);
		}
	}

	public void stop() {
		untilStrike = 0;
		enemy = null;
	}

	public void begin(LivingEntity target) {
		enemy = target;
		WeaponProfile main = WeaponProfiles.of(npc.getMainHandItem());
		offHand = false;
		blows++;
		if (main == null) {
			interval = Math.max(1, (int) (20.0D / speed()));
			untilNext = interval;
			npc.swing(InteractionHand.MAIN_HAND);
			npc.doHurtTarget(target);
			last = new Report(null, interval, 0, false, List.of(target));
			return;
		}
		WeaponProfile other = WeaponProfiles.of(npc.getOffhandItem());
		boolean dual = other != null && !main.twoHanded() && !other.twoHanded();
		offHand = dual && combo % 2 == 1;
		profile = offHand ? other : main;
		int step = dual ? combo / 2 : combo;
		List<WeaponProfile.Swing> usable = profile.swings().stream().filter(w -> w.conditions().stream().allMatch(c -> met(c, dual, main, other))).toList();
		if (usable.isEmpty()) {
			usable = profile.swings();
		}
		swing = usable.get(step % usable.size());
		combo++;
		interval = Math.max(profile.minInterval(), (int) Math.round(20.0D / (withHand(this::speed) * (dual ? 1.2D : 1.0D))));
		interval = Math.max(AWNpcConfig.MIN_INTERVAL.get(), interval);
		windup = Math.min(interval, Math.max(AWNpcConfig.MIN_WINDUP.get(), (int) Math.round(interval * swing.windup())));
		untilNext = interval;
		untilStrike = windup;
		face(target);
		npc.swing(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		PacketDistributor.sendToPlayersTrackingEntity(npc, new WeaponSwing(npc.getId(), swing.animation(), offHand, interval, windup, (float) swing.strike()));
		sound(swing.sound());
	}

	private double speed() {
		return Math.max(0.1D, npc.getAttributeValue(Attributes.ATTACK_SPEED));
	}

	private void sound(@Nullable WeaponProfile.Sound s) {
		ResourceLocation id = s == null ? null : ResourceLocation.tryParse(s.id());
		SoundEvent event = id == null ? null : BuiltInRegistries.SOUND_EVENT.get(id);
		if (event != null) {
			npc.level().playSound(null, npc, event, npc.getSoundSource(), s.volume(), s.pitch() + (npc.getRandom().nextFloat() * 2.0F - 1.0F) * s.randomness());
		}
	}

	/** The blow lands: on the enemy and on every other enemy within the swing, but never on bystanders. */
	private void sweep() {
		double range = range(profile);
		Vec3 eye = npc.getEyePosition();
		List<LivingEntity> hit = new ArrayList<>();
		for (LivingEntity e : npc.level().getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(range + 1.0D), LivingEntity::isAlive)) {
			if (e != npc && npc.canAttack(e) && (e == enemy || npc.isEnemy(e))
					&& SwingGeometry.touches(eye, npc.getXRot(), npc.getYRot(), swing.shape(), range, swing.angle(), e.getBoundingBox()) && npc.hasLineOfSight(e)) {
				hit.add(e);
			}
		}
		hit.sort(Comparator.comparingDouble(e -> e.distanceToSqr(npc)));
		// The rule Better Combat has for players: up to half the damage is lost when hitting five or more.
		double spread = 1.0D - 0.5D / 4.0D * Math.min(4, Math.max(0, hit.size() - 1));
		withHand(() -> {
			AttributeInstance attack = npc.getAttribute(Attributes.ATTACK_DAMAGE);
			attack.addTransientModifier(new AttributeModifier(SWING, swing.damage() * spread - 1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			try {
				for (LivingEntity e : hit) {
					if (!npc.doHurtTarget(e) && e == enemy && e.isBlocking()) {
						untilNext += AWNpcConfig.BLOCKED_PAUSE.get(); // off balance, which is the moment to strike back
					}
				}
			} finally {
				attack.removeModifier(SWING);
			}
			return null;
		});
		last = new Report(swing.animation(), interval, windup, offHand, hit);
	}

	/** Runs with the off-hand weapon acting as the main one, then restores everything. */
	private <T> T withHand(Supplier<T> body) {
		if (!offHand) {
			return body.get();
		}
		ItemStack main = npc.getMainHandItem();
		ItemStack off = npc.getOffhandItem();
		AttributeMap map = npc.getAttributes();
		map.removeAttributeModifiers(wielding(main));
		map.addTransientAttributeModifiers(wielding(off));
		hold(off, main);
		try {
			return body.get();
		} finally {
			map.removeAttributeModifiers(wielding(off));
			map.addTransientAttributeModifiers(wielding(main));
			hold(main, npc.getMainHandItem()); // the off-hand weapon may have broken
		}
	}

	/** What the item adds to whoever fights with it, with its enchantments. */
	private static Multimap<Holder<Attribute>, AttributeModifier> wielding(ItemStack stack) {
		Multimap<Holder<Attribute>, AttributeModifier> out = HashMultimap.create();
		if (!stack.isEmpty()) {
			stack.forEachModifier(EquipmentSlot.MAINHAND, out::put);
		}
		return out;
	}

	private void hold(ItemStack main, ItemStack off) {
		npc.setItemSlot(EquipmentSlot.MAINHAND, main);
		npc.setItemSlot(EquipmentSlot.OFFHAND, off);
	}

	private boolean met(String condition, boolean dual, WeaponProfile main, @Nullable WeaponProfile other) {
		return switch (condition) {
			case "NOT_DUAL_WIELDING" -> !dual;
			case "DUAL_WIELDING_ANY" -> dual;
			case "DUAL_WIELDING_SAME" -> dual && npc.getMainHandItem().is(npc.getOffhandItem().getItem());
			case "DUAL_WIELDING_SAME_CATEGORY" -> dual && main.category() != null && main.category().equals(other.category());
			case "NO_OFFHAND_ITEM" -> npc.getOffhandItem().isEmpty();
			case "OFF_HAND_SHIELD" -> npc.getOffhandItem().getItem() instanceof ShieldItem;
			case "MAIN_HAND_ONLY" -> !offHand;
			case "OFF_HAND_ONLY" -> offHand;
			case "MOUNTED" -> npc.isPassenger();
			case "NOT_MOUNTED" -> !npc.isPassenger();
			default -> true;
		};
	}

	/** Eye to the nearest point of the box, the same measure the hit test uses. */
	private double gap(LivingEntity to) {
		return Math.sqrt(to.getBoundingBox().distanceToSqr(npc.getEyePosition()));
	}

	private void face(LivingEntity e) {
		Vec3 d = e.getBoundingBox().getCenter().subtract(npc.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		npc.setYRot(yaw);
		npc.setYHeadRot(yaw);
		npc.setYBodyRot(yaw);
		npc.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
	}
}
