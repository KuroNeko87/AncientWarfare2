package net.shadowmage.ancientwarfare.structure.compat;

import net.spell_engine.internals.target.EntityRelations;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import javax.annotation.Nullable;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.structure.encounter.SpellCasting;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.delivery.SpellDelivery;
import net.spell_engine.internals.target.SpellIntents;
import net.spell_engine.internals.target.SpellTarget;
import net.spell_engine.utils.SoundHelper;
import net.spell_power.api.SpellPower;

/**
 * Spells of Spell Engine and the mods built on it, such as Wizards. The calls are those it uses for its own summoned creatures. They lie in its
 * "internals" and may change; then the integration reports a failure and creatures fight without these spells. Checked with 1.10.9.
 */
public final class SpellEngineSpells implements SpellCasting.Provider {
	/** What a creature without magic equipment can do, for each level. A beginner with a wand has about 4. */
	private static final double POWER = 2.0D;

	public SpellEngineSpells() {
		EntityRelations.registerTeamMatcher("ancientwarfare", SpellEngineSpells::relation);
	}

	/** Spell Engine sorts creatures by their kind, as a player sees them. Ours know better who is whose friend. */
	@Nullable
	private static EntityRelations.TeamRelation relation(Entity caster, Entity other) {
		if (caster.level().isClientSide || !(other instanceof LivingEntity living)) {
			return null;
		}
		boolean friend;
		boolean enemy;
		if (caster instanceof FactionNpc npc) {
			friend = other instanceof FactionNpc comrade && comrade.faction().equals(npc.faction());
			enemy = npc.isEnemy(living);
		} else if (caster instanceof HiredNpc npc) {
			friend = npc.isFriend(living);
			enemy = npc.isEnemy(living);
		} else if (caster instanceof Player player && other instanceof HiredNpc npc && npc.isFriend(player)) {
			return new EntityRelations.TeamRelation(true, false);
		} else {
			return caster instanceof Mob mob && mob.getTarget() == other ? new EntityRelations.TeamRelation(false, true) : null;
		}
		if (friend) {
			return new EntityRelations.TeamRelation(true, false);
		}
		return new EntityRelations.TeamRelation(!enemy && ((Mob) caster).getTarget() != other, true); // bystanders are only hit if aimed at
	}

	@Nullable
	private static Holder<Spell> spell(ResourceLocation id) {
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		Registry<Spell> all = server == null ? null : server.registryAccess().registry(SpellRegistry.KEY).orElse(null);
		return all == null ? null : all.getHolder(id).orElse(null);
	}

	/** Passive ones are no spells to cast. */
	@Override
	public boolean knows(ResourceLocation id) {
		Holder<Spell> spell = spell(id);
		return spell != null && spell.value().active != null;
	}

	@Override
	public int castTime(ResourceLocation id, int level) {
		Holder<Spell> spell = spell(id);
		return spell == null || spell.value().active == null || spell.value().active.cast == null ? 0 : Math.max(0, Math.round(spell.value().active.cast.duration * 20.0F));
	}

	@Nullable
	@Override
	public Object start(Mob caster, LivingEntity target, ResourceLocation id, int level) {
		try {
			Holder<Spell> spell = spell(id);
			if (spell == null || spell.value().active == null || spell.value().range > 0.0F && caster.distanceTo(target) > SpellParameters.getRange(caster, spell) + target.getBbWidth()) {
				return null;
			}
			if (spell.value().active.cast != null && spell.value().active.cast.start_sound != null) {
				SoundHelper.playSound(caster.level(), caster, spell.value().active.cast.start_sound);
			}
			caster.setAggressive(true);
			return spell;
		}
		catch (RuntimeException | LinkageError e) {
			broken(e);
			return null;
		}
	}

	@Override
	public boolean tick(Mob caster, LivingEntity target, ResourceLocation id, int level, int remaining, Object state) {
		try {
			@SuppressWarnings("unchecked")
			Holder<Spell> spell = (Holder<Spell>) state;
			boolean channeled = SpellParameters.isChanneled(spell.value());
			if (channeled ? remaining % Math.max(1, spell.value().active.cast.channelTicks()) == 0 : remaining <= 0) {
				release(caster, target, spell, level, channeled);
				caster.swing(InteractionHand.MAIN_HAND);
			}
			return true;
		}
		catch (RuntimeException | LinkageError e) {
			broken(e);
			return false;
		}
	}

	private static void release(Mob caster, LivingEntity target, Holder<Spell> spell, int level, boolean channeled) {
		caster.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter()); // it aims where the caster looks
		SpellTarget.SearchResult aim = SpellTarget.findTargets(caster, spell, SpellTarget.SearchResult.empty(), true);
		if (aim.entities().isEmpty() && spell.value().target != null && spell.value().target.type == Spell.Target.Type.AIM) {
			aim = SpellTarget.SearchResult.of(target);
		}
		SpellPower.Result own = SpellPower.getSpellPower(spell.value().school, caster);
		SpellPower.Result power = new SpellPower.Result(own.school(), Math.max(own.baseValue(), POWER * level), own.criticalChance(), own.criticalDamage());
		SpellExecution.ImpactContext context = new SpellExecution.ImpactContext().power(power).target(SpellIntents.focusMode(spell.value()));
		if (channeled) {
			context = context.channeled(SpellParameters.channelValueMultiplier(spell.value()));
		}
		SpellDelivery.resolveAndDeliver(caster.level(), caster, spell, aim, context, done -> {});
		if (spell.value().release != null && spell.value().release.sound != null) {
			SoundHelper.playSound(caster.level(), caster, spell.value().release.sound);
		}
	}

	@Override
	public void finish(Mob caster, ResourceLocation id, int level, Object state, boolean cancelled) {
		caster.setAggressive(false);
	}

	private static void broken(Throwable e) {
		if (e instanceof LinkageError) {
			Integration.SPELL_ENGINE.failed(e);
		} else {
			AncientWarfareCore.LOG.warn("A spell of Spell Engine went wrong", e);
		}
	}
}
