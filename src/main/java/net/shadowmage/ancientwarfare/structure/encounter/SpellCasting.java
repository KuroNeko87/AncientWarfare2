package net.shadowmage.ancientwarfare.structure.encounter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;

import javax.annotation.Nullable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Lets any creature cast spells. Providers supply the spells: Iron's Spells 'n Spellbooks, and Spell Engine for those the first does not know.
 * Without a provider the creature simply fights without spells.
 */
public final class SpellCasting {
	public interface Provider {
		boolean knows(ResourceLocation spell);

		/** Ticks from start to effect. */
		int castTime(ResourceLocation spell, int level);

		/** Every tick while casting. @return false to stop */
		boolean tick(Mob caster, LivingEntity target, ResourceLocation spell, int level, int remaining, Object state);

		/** @return state for one cast, or null if the caster cannot cast now */
		@Nullable
		Object start(Mob caster, LivingEntity target, ResourceLocation spell, int level);

		void finish(Mob caster, ResourceLocation spell, int level, Object state, boolean cancelled);
	}

	private static final Map<Integration, Provider> PROVIDERS = new EnumMap<>(Integration.class);

	private SpellCasting() {}

	private interface Maker {
		Provider make() throws ReflectiveOperationException;
	}

	@Nullable
	private static Provider provider(Integration mod, Maker maker) {
		if (!mod.active()) {
			return null;
		}
		Provider known = PROVIDERS.get(mod);
		if (known == null) {
			try {
				known = maker.make();
				PROVIDERS.put(mod, known);
			}
			catch (ReflectiveOperationException | LinkageError e) {
				mod.failed(e);
			}
		}
		return known;
	}

	/** Who can cast it; the first one that knows it. */
	@Nullable
	public static Provider provider(ResourceLocation spell) {
		Provider irons = provider(Integration.IRONS_SPELLS, IronsSpells::new);
		if (irons != null && irons.knows(spell)) {
			return irons;
		}
		Provider engine = engine();
		return engine != null && engine.knows(spell) ? engine : null;
	}

	@Nullable
	private static Provider engine() {
		return provider(Integration.SPELL_ENGINE, () -> new net.shadowmage.ancientwarfare.structure.compat.SpellEngineSpells());
	}

	/** When a server starts, so that players' spells spare their own people from the beginning. */
	public static void prepare() {
		engine();
	}

	private record Known(Provider by, Encounter.Spell spell) {}

	/** @param spells list of {id, level, cooldown} */
	public static void equip(Mob mob, ListTag spells) {
		List<Known> known = new ArrayList<>();
		for (Tag t : spells) {
			CompoundTag s = (CompoundTag) t;
			ResourceLocation id = ResourceLocation.tryParse(s.getString("id"));
			Replacements.Resolution r = id == null ? null : Replacements.resolve(ReplacementType.SPELL, id, ReplacementContext.NONE);
			Provider p = r == null || r.empty() ? null : provider(r.id());
			if (p != null) {
				known.add(new Known(p, new Encounter.Spell(r.id(), Math.max(1, s.getInt("level")), Math.max(20, s.getInt("cooldown")))));
			}
		}
		if (!known.isEmpty()) {
			mob.goalSelector.addGoal(1, new CastGoal(mob, known));
		}
	}

	private static final class CastGoal extends Goal {
		private static final double RANGE = 20.0D;
		private final Mob mob;
		private final List<Known> spells;
		private final int[] ready;
		private int current;
		private int remaining;
		@Nullable
		private Object state;

		private CastGoal(Mob mob, List<Known> spells) {
			this.mob = mob;
			this.spells = spells;
			ready = new int[spells.size()];
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = mob.getTarget();
			if (target == null || !target.isAlive() || mob.distanceToSqr(target) > RANGE * RANGE || !mob.getSensing().hasLineOfSight(target)) {
				return false;
			}
			List<Integer> usable = new ArrayList<>();
			for (int i = 0; i < ready.length; i++) {
				if (mob.tickCount >= ready[i]) {
					usable.add(i);
				}
			}
			if (usable.isEmpty()) {
				return false;
			}
			current = usable.get(mob.getRandom().nextInt(usable.size()));
			return true;
		}

		@Override
		public void start() {
			Encounter.Spell spell = spells.get(current).spell();
			Provider provider = spells.get(current).by();
			ready[current] = mob.tickCount + spell.cooldown();
			LivingEntity target = mob.getTarget();
			mob.lookAt(target, 180.0F, 90.0F);
			state = provider.start(mob, target, spell.id(), spell.level());
			remaining = provider.castTime(spell.id(), spell.level());
			mob.getNavigation().stop();
		}

		@Override
		public boolean canContinueToUse() {
			return state != null && remaining >= 0 && mob.getTarget() != null && mob.getTarget().isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity target = mob.getTarget();
			if (state == null || target == null) {
				return;
			}
			mob.getLookControl().setLookAt(target, 180.0F, 90.0F);
			Encounter.Spell spell = spells.get(current).spell();
			Provider provider = spells.get(current).by();
			if (!provider.tick(mob, target, spell.id(), spell.level(), remaining, state) || remaining-- <= 0) {
				provider.finish(mob, spell.id(), spell.level(), state, false);
				state = null;
			}
		}

		@Override
		public void stop() {
			if (state != null) {
				spells.get(current).by().finish(mob, spells.get(current).spell().id(), spells.get(current).spell().level(), state, true);
				state = null;
			}
		}
	}

	/** By reflection, because that mod may only be used, not shipped or required, and no build repository of ours may carry it. Checked with 3.16.5. */
	private static final class IronsSpells implements Provider {
		private final Method getSpell;
		private final Method castTime;
		private final Method castType;
		private final Method precheck;
		private final Method onPreCast;
		private final Method onCastTick;
		private final Method onCast;
		private final Method onComplete;
		private final Method initiate;
		private final Method countDown;
		private final Method resetCasting;
		private final Constructor<?> magicData;
		private final Constructor<?> synced;
		private final Method setSynced;
		private final Object fromMob;
		private final Object none;

		private IronsSpells() throws ReflectiveOperationException {
			String api = "io.redspace.ironsspellbooks.api.";
			Class<?> spell = Class.forName(api + "spells.AbstractSpell");
			Class<?> data = Class.forName(api + "magic.MagicData");
			Class<?> source = Class.forName(api + "spells.CastSource");
			Class<?> registry = Class.forName(api + "registry.SpellRegistry");
			getSpell = registry.getMethod("getSpell", ResourceLocation.class);
			none = registry.getMethod("none").invoke(null);
			castTime = spell.getMethod("getCastTime", int.class);
			castType = spell.getMethod("getCastType");
			precheck = spell.getMethod("checkPreCastConditions", Level.class, int.class, LivingEntity.class, data);
			onPreCast = spell.getMethod("onServerPreCast", Level.class, int.class, LivingEntity.class, data);
			onCastTick = spell.getMethod("onServerCastTick", Level.class, int.class, LivingEntity.class, data);
			onCast = spell.getMethod("onCast", Level.class, int.class, LivingEntity.class, source, data);
			onComplete = spell.getMethod("onServerCastComplete", Level.class, int.class, LivingEntity.class, data, boolean.class);
			initiate = data.getMethod("initiateCast", spell, int.class, int.class, source, String.class);
			countDown = data.getMethod("handleCastDuration");
			resetCasting = data.getMethod("resetCastingState");
			magicData = data.getConstructor(boolean.class);
			Class<?> shared = Class.forName("io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData");
			synced = shared.getConstructor(LivingEntity.class);
			setSynced = data.getMethod("setSyncedData", shared);
			fromMob = source.getField("MOB").get(null);
		}

		@Nullable
		private Object spell(ResourceLocation id) {
			try {
				Object found = getSpell.invoke(null, id);
				return found == null || found == none ? null : found;
			}
			catch (ReflectiveOperationException e) {
				return null;
			}
		}

		@Override
		public boolean knows(ResourceLocation id) {
			return spell(id) != null;
		}

		@Override
		public int castTime(ResourceLocation id, int level) {
			try {
				return (int) castTime.invoke(spell(id), level);
			}
			catch (ReflectiveOperationException e) {
				return 0;
			}
		}

		@Nullable
		@Override
		public Object start(Mob caster, LivingEntity target, ResourceLocation id, int level) {
			try {
				Object spell = spell(id);
				Object data = magicData.newInstance(true);
				setSynced.invoke(data, synced.newInstance(caster));
				if (!(boolean) precheck.invoke(spell, caster.level(), level, caster, data)) {
					return null;
				}
				initiate.invoke(data, spell, level, castTime(id, level), fromMob, "");
				onPreCast.invoke(spell, caster.level(), level, caster, data);
				return data;
			}
			catch (ReflectiveOperationException e) {
				AncientWarfareCore.LOG.warn("{} could not start {}: {}", caster.getType(), id, String.valueOf(e.getCause()));
				return null;
			}
		}

		@Override
		public boolean tick(Mob caster, LivingEntity target, ResourceLocation id, int level, int remaining, Object data) {
			try {
				Object spell = spell(id);
				countDown.invoke(data);
				onCastTick.invoke(spell, caster.level(), level, caster, data);
				boolean continuous = castType.invoke(spell).toString().equals("CONTINUOUS");
				if (continuous ? remaining % 10 == 0 : remaining <= 0) {
					onCast.invoke(spell, caster.level(), level, caster, fromMob, data);
					caster.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				}
				return true;
			}
			catch (ReflectiveOperationException e) {
				AncientWarfareCore.LOG.warn("{} could not cast {}: {}", caster.getType(), id, String.valueOf(e.getCause()));
				return false;
			}
		}

		@Override
		public void finish(Mob caster, ResourceLocation id, int level, Object data, boolean cancelled) {
			try {
				onComplete.invoke(spell(id), caster.level(), level, caster, data, cancelled);
				resetCasting.invoke(data);
			}
			catch (ReflectiveOperationException e) {
				AncientWarfareCore.LOG.debug("{} did not end cleanly", id, e);
			}
		}
	}
}
