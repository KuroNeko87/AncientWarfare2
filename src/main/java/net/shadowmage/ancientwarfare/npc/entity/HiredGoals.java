package net.shadowmage.ancientwarfare.npc.entity;

import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.item.Route;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/** What people of players do by themselves. The order of importance is in {@link HiredNpc}. */
final class HiredGoals {
	/** Farther than this the way is found in stages. */
	private static final double STAGE = 40.0D;
	private static final int LAST_STEPS = 20;

	private HiredGoals() {}

	/** Going somewhere, however far it is. */
	private abstract static class Walk extends Goal {
		final HiredNpc npc;
		private int wait;
		/** Where the last path should lead, and how far that was. */
		@Nullable
		private Vec3 goal;
		private double before;
		/** So many paths in a row have brought nothing. */
		private int failed;
		private int steps;

		Walk(HiredNpc npc) {
			this.npc = npc;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		/** @return true when it has arrived */
		boolean walk(Vec3 to, double near) {
			if (npc.position().distanceToSqr(to) <= near * near) {
				npc.getNavigation().stop();
				npc.task(NpcTask.MOVE, false);
				goal = null;
				failed = 0;
				return true;
			}
			double far = npc.position().distanceTo(to);
			wait--;
			boolean ask = wait <= 0;
			if (goal == null || goal.distanceToSqr(to) > 1.0D) {
				failed = 0;
				steps = 0;
				ask |= npc.getNavigation().isDone();
			} else if (npc.getNavigation().isDone()) {
				if (steps < LAST_STEPS && straight(to, far)) { // paths lead to blocks, not to points
					steps++;
					npc.getMoveControl().setWantedPosition(to.x, to.y, to.z, 1.0D);
					return false;
				}
				if (far < before - 0.5D) {
					failed = 0;
					steps = 0;
					ask = true;
				} else if (ask || failed == 0) {
					wait = adjustedTickDelay(Math.min(100, 10 << failed)); // ever more seldom
					ask &= failed > 0;
					failed = Math.min(failed + 1, 10);
				}
			} else if (far < before - 0.5D) {
				failed = 0;
				steps = 0;
			}
			npc.task(NpcTask.MOVE, !stuck(to));
			if (ask) {
				wait = Math.max(wait, adjustedTickDelay(20));
				goal = to;
				before = far;
				Vec3 stage = npc.position().distanceToSqr(to) <= STAGE * STAGE ? to : DefaultRandomPos.getPosTowards(npc, 32, 10, to, Math.PI / 4.0D);
				if (stage != null) {
					npc.getNavigation().moveTo(stage.x, stage.y, stage.z, 1.0D);
				}
			}
			return false;
		}

		/** He has tried and stands as near as he gets. Goes on trying now and then. */
		boolean stuck(Vec3 to) {
			return npc.getNavigation().isDone() && failed >= (npc.position().distanceToSqr(to) <= 9.0D ? 1 : 4);
		}

		/** Whether the last blocks can be walked without a path: level, nothing in the way, and ground there. */
		private boolean straight(Vec3 to, double far) {
			return far <= 2.0D && npc.onGround() && Math.abs(to.y - npc.getY()) <= 0.6D && npc.level().noCollision(npc, npc.getBoundingBox().move(to.subtract(npc.position()).add(0.0D, 0.01D, 0.0D)))
					&& !npc.level().noCollision(npc, npc.getBoundingBox().move(to.subtract(npc.position()).add(0.0D, -0.6D, 0.0D)));
		}

		boolean walk(BlockPos to, double near) {
			return walk(Vec3.atBottomCenterOf(to), near);
		}

		@Override
		public void start() {
			wait = 0;
			goal = null;
			failed = 0;
			steps = 0;
		}

		@Override
		public void stop() {
			npc.getNavigation().stop();
			npc.task(NpcTask.MOVE, false);
		}
	}

	/** Does what the baton said, before anything else. Going somewhere to fight and guarding give way to a fight. */
	static final class Obey extends Walk {
		Obey(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			NpcCommand c = npc.command();
			if (c != null && c.type() == NpcCommand.Type.ATTACK_AREA && npc.kind() == HiredKind.SIEGE_ENGINEER) {
				return false; // he shoots there
			}
			return c != null && (c.type() == NpcCommand.Type.MOVE || npc.getTarget() == null);
		}

		@Override
		public void tick() {
			NpcCommand c = npc.command();
			if (c == null) {
				return;
			}
			if (c.type() != NpcCommand.Type.GUARD) {
				if (walk(c.pos(), 2.5D)) {
					npc.done();
					if (npc.home() == null && c.type() == NpcCommand.Type.MOVE) {
						npc.setHome(npc.blockPosition()); // stays where it was sent
					}
				}
				return;
			}
			Entity e = npc.level() instanceof ServerLevel server ? server.getEntity(c.entity()) : null;
			if (e == null || !e.isAlive()) {
				npc.done();
				return;
			}
			npc.task(NpcTask.GUARD, true);
			if (walk(e.position(), 3.0D) && e instanceof AbstractHorse horse) {
				if (npc.getVehicle() == horse) {
					npc.stopRiding();
				} else if (!horse.isVehicle() && horse.isTamed() && Access.allows((ServerLevel) npc.level(), horse.blockPosition(), npc.owner(), Access.Action.USE)) {
					npc.startRiding(horse);
				}
				npc.done();
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.GUARD, false);
		}
	}

	/** Runs after a player who asked for it, and only for the player's sake turns its back on an enemy. */
	static final class Follow extends Walk {
		@Nullable
		private Player leader;

		Follow(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			leader = npc.following() == null ? null : npc.level().getPlayerByUUID(npc.following());
			if (leader != null && !npc.mayCommand(leader)) {
				npc.follow(null);
				leader = null;
			}
			return leader != null && !leader.isSpectator();
		}

		@Override
		public void tick() {
			npc.task(NpcTask.FOLLOW, true);
			npc.getLookControl().setLookAt(leader, 10.0F, npc.getMaxHeadXRot());
			walk(leader.position(), 4.0D);
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.FOLLOW, false);
		}
	}

	/** Walks where another mod has sent him, and stays there. In a hurry before fighting, otherwise after it. */
	static final class Errand extends Walk {
		private final boolean hurried;

		Errand(HiredNpc npc, boolean hurried) {
			super(npc);
			this.hurried = hurried;
			setFlags(EnumSet.of(Flag.MOVE)); // may look around
		}

		@Override
		public boolean canUse() {
			return npc.outside().walks(hurried);
		}

		@Override
		public void tick() {
			npc.task(npc.outside().follows() ? NpcTask.FOLLOW : NpcTask.GUARD, true);
			Vec3 to = npc.outside().destination();
			if (to == null) {
				npc.getNavigation().stop();
				npc.task(NpcTask.MOVE, false);
			} else {
				boolean there = walk(to, npc.outside().near());
				npc.outside().walked(to, there || stuck(to));
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.FOLLOW, false);
			npc.task(NpcTask.GUARD, false);
		}
	}

	/** Whoever cannot fight runs home, or simply away, and calls soldiers of the same side. */
	static final class Flee extends Walk {
		private static final double SEES = 16.0D;
		@Nullable
		private LivingEntity danger;
		private int look;
		private int safe;
		@Nullable
		private Vec3 away;

		Flee(HiredNpc npc) {
			super(npc);
		}

		/** Players are not feared before they strike, nor people who cannot fight themselves. */
		private boolean frightens(LivingEntity e) {
			return e.isAlive() && (e == npc.getLastHurtByMob() ? npc.canAttack(e) : !(e instanceof Player) && !(e instanceof Npc other && !other.fighter()) && npc.isEnemy(e));
		}

		private void search() {
			danger = npc.level().getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(SEES, 3.0D, SEES), e -> frightens(e) && npc.getSensing().hasLineOfSight(e)).stream()
					.min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
			if (danger != null) {
				safe = 100;
				for (HiredNpc soldier : npc.level().getEntitiesOfClass(HiredNpc.class, npc.getBoundingBox().inflate(SEES * 2.0D), n -> n.kind() == HiredKind.COMBAT && n.getTarget() == null && n.command() == null)) {
					Relation relation = npc.relation(soldier);
					if (relation != null && relation.mayCommand() && soldier.canAttack(danger)) {
						soldier.setTarget(danger);
					}
				}
			}
		}

		@Override
		public boolean canUse() {
			if (--look > 0) {
				return false;
			}
			look = adjustedTickDelay(5);
			search();
			return danger != null;
		}

		@Override
		public boolean canContinueToUse() {
			return safe > 0;
		}

		@Override
		public void tick() {
			npc.task(NpcTask.FLEE, true);
			safe -= 2;
			if (--look <= 0) {
				look = 5;
				search();
			}
			BlockPos home = npc.home();
			if (home != null && (danger == null || !home.closerToCenterThan(danger.position(), 6.0D))) {
				walk(home, 2.0D);
				return;
			}
			if (danger != null && (away == null || npc.position().distanceToSqr(away) < 4.0D || npc.getNavigation().isDone())) {
				away = DefaultRandomPos.getPosAway(npc, 16, 7, danger.position());
			}
			if (away != null) {
				walk(away, 1.5D);
			}
		}

		@Override
		public void stop() {
			super.stop();
			danger = null;
			away = null;
			npc.task(NpcTask.FLEE, false);
		}
	}

	/** While the town hall gives the alarm, everybody gathers where the food is. Soldiers do not leave a fight for it. */
	static final class Shelter extends Walk {
		Shelter(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			return npc.alarmed() && npc.larder() != null;
		}

		@Override
		public void tick() {
			npc.task(NpcTask.ALARM, true);
			if (npc.larder() != null) {
				walk(npc.larder(), AWNpcConfig.ACTION_RANGE.get());
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.ALARM, false);
		}
	}

	/** Goes to eat when there is nothing left, and then eats its fill. */
	static final class FetchFood extends Walk {
		private int nextAt;

		FetchFood(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			return npc.hungry() && npc.tickCount >= nextAt && npc.larder() != null && !npc.peddles();
		}

		@Override
		public boolean canContinueToUse() {
			return npc.tickCount >= nextAt && npc.larder() != null;
		}

		@Override
		public void tick() {
			npc.task(NpcTask.UPKEEP, true);
			BlockPos pos = npc.larder();
			if (pos != null && walk(pos, AWNpcConfig.ACTION_RANGE.get())) {
				npc.getLookControl().setLookAt(Vec3.atCenterOf(pos));
				npc.eatFrom(pos);
				nextAt = npc.tickCount + 100; // full, or there was nothing, or it may not
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.UPKEEP, false);
		}
	}

	/** Without food nobody works, patrols or follows; it only defends itself. */
	static final class Hungry extends Walk {
		Hungry(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			return npc.hungry() && npc.getTarget() == null;
		}

		@Override
		public void tick() {
			npc.task(NpcTask.HUNGRY, true);
			if (npc.home() != null) {
				walk(npc.home(), 3.0D);
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.HUNGRY, false);
		}
	}

	static final class Fight extends Npc.Melee {
		private final HiredNpc npc;

		Fight(HiredNpc npc) {
			super(npc);
			this.npc = npc;
		}

		/** Standing ground, it only takes on who comes within reach. */
		private boolean allowed() {
			return !npc.is("archer") && (!npc.holds() || npc.getTarget() != null && npc.melee().inReach(npc.getTarget()));
		}

		@Override
		public boolean canUse() {
			return allowed() && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return allowed() && super.canContinueToUse();
		}
	}

	static final class Shoot extends ArcheryGoal {
		private final HiredNpc npc;

		Shoot(HiredNpc npc) {
			super(npc, () -> AWNpcConfig.ARCHER_RANGE.get(), 35);
			this.npc = npc;
		}

		@Override
		protected boolean pursues() {
			return !npc.holds();
		}

		@Override
		public boolean canUse() {
			return npc.is("archer") && !npc.outside().strays() && super.canUse();
		}

		@Override
		public void start() {
			super.start();
			npc.task(NpcTask.ATTACK, true);
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.ATTACK, false);
		}
	}

	/** From point to point as written on the order, with a short rest at each. */
	static final class Patrol extends Walk {
		private static final int REST = 50;
		private int rest;

		Patrol(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			return npc.getTarget() == null && Orders.Patrol.read(npc.paper(HiredNpc.ORDERS)).in(npc.level());
		}

		@Override
		public void tick() {
			npc.task(NpcTask.PATROL, true);
			List<BlockPos> points = Orders.Patrol.read(npc.paper(HiredNpc.ORDERS)).points();
			if (points.isEmpty()) {
				return;
			}
			npc.patrolIndex = Math.floorMod(npc.patrolIndex, points.size());
			if (walk(points.get(npc.patrolIndex).above(), 2.0D) && (rest += 2) >= REST) {
				rest = 0;
				npc.patrolIndex = (npc.patrolIndex + 1) % points.size();
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.PATROL, false);
		}
	}

	/** Goes round its route and at each stop puts into its backpack or takes out what the order says. The more it was, the longer that takes. */
	static final class Carry extends Walk {
		/** Before it goes on from where there was nothing to do. */
		private static final int GLANCE = 10;
		private int glance;

		Carry(HiredNpc npc) {
			super(npc);
		}

		@Nullable
		private IItemHandler backpack() {
			return npc.getMainHandItem().getCapability(Capabilities.ItemHandler.ITEM);
		}

		@Override
		public boolean canUse() {
			Route route = Route.read(npc.paper(HiredNpc.ORDERS));
			return !npc.hungry() && !npc.shouldBeHome() && !npc.alarmed() && route != null && route.in(npc.level()) && backpack() != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		private void next(Route route) {
			npc.workIndex = (npc.workIndex + 1) % route.points().size();
			npc.workTime = 0;
			glance = 0;
		}

		@Override
		public void tick() {
			npc.task(NpcTask.WORK, true);
			Route route = Route.read(npc.paper(HiredNpc.ORDERS));
			IItemHandler backpack = backpack();
			if (route == null || route.points().isEmpty() || backpack == null) {
				return;
			}
			npc.workIndex = Math.floorMod(npc.workIndex, route.points().size());
			Route.Point point = route.points().get(npc.workIndex);
			npc.getLookControl().setLookAt(Vec3.atCenterOf(point.pos()));
			if (!walk(point.pos(), AWNpcConfig.ACTION_RANGE.get())) {
				npc.workTime = 0;
				glance = 0;
				return;
			}
			if (npc.workTime > 0) {
				if (npc.workTime % 10 == 0) {
					npc.swing(InteractionHand.MAIN_HAND);
				}
				if (--npc.workTime == 0) {
					next(route);
				}
				return;
			}
			if (glance > 0) {
				if (--glance == 0) {
					next(route);
				}
				return;
			}
			IItemHandler block = npc.container(point.pos(), point.side());
			int stacks = block == null ? 0 : Handover.handOver(point, backpack, block, npc::spill);
			if (stacks > 0) {
				npc.addExperience(stacks * AWNpcConfig.XP_PER_MOVE.get());
				npc.workTime = Math.max(1, (AWNpcConfig.WORK_TICKS.get() - 30 - npc.levels().level()) * stacks);
			} else {
				glance = GLANCE;
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.WORK, false);
		}
	}

	/**
	 * Walks from stop to stop and waits for customers. From stops that say so it goes to eat, leaves what it earned in its store and gets new goods.
	 * At night and in the rain it stays at the nearer of the two stops it is between.
	 */
	static final class Peddle extends Walk {
		private static final double NEAR = 3.0D;
		private static final int TRY_AGAIN = 100;

		private enum Errand { NONE, EAT, BRING, FETCH }

		private Errand errand = Errand.NONE;
		private int tryAt;
		private int shelter = -1;

		Peddle(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			return npc.peddles();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		private void next(Shop shop) {
			npc.workIndex = (npc.workIndex + 1) % shop.stops().size();
			npc.workTime = 0;
			errand = Errand.NONE;
		}

		private void show(NpcTask now) {
			for (NpcTask t : new NpcTask[] {NpcTask.HOME, NpcTask.UPKEEP, NpcTask.WORK}) {
				npc.task(t, t == now);
			}
		}

		@Override
		public void tick() {
			Shop shop = Shop.read(npc.paper(HiredNpc.ORDERS));
			if (shop == null || shop.stops().isEmpty()) {
				return;
			}
			int size = shop.stops().size();
			npc.workIndex = Math.floorMod(npc.workIndex, size);
			Player customer = npc.stall().customer();
			if (customer != null) {
				npc.getNavigation().stop();
				npc.task(NpcTask.MOVE, false);
				npc.getLookControl().setLookAt(customer, 30.0F, 30.0F);
				return;
			}
			if (npc.shouldBeHome()) {
				show(NpcTask.HOME);
				errand = Errand.NONE;
				npc.workTime = 0;
				if (shelter < 0 || shelter >= size) {
					int last = Math.floorMod(npc.workIndex - 1, size);
					shelter = shop.stops().get(last).pos().distSqr(npc.blockPosition()) < shop.stops().get(npc.workIndex).pos().distSqr(npc.blockPosition()) ? last : npc.workIndex;
				}
				walk(shop.stops().get(shelter).pos().above(), NEAR);
				return;
			}
			shelter = -1;
			switch (errand) {
				case NONE -> {
					show(NpcTask.WORK);
					Shop.Stop stop = shop.stops().get(npc.workIndex);
					if (walk(stop.pos().above(), NEAR) && ++npc.workTime > stop.ticks()) {
						npc.workTime = 0;
						if (stop.eat()) {
							errand = Errand.EAT;
							tryAt = 0;
						} else {
							next(shop);
						}
					}
				}
				case EAT -> {
					show(NpcTask.UPKEEP);
					BlockPos larder = npc.larder();
					if (larder == null || !npc.needsFood()) {
						errand = Errand.BRING;
					} else if (walk(larder, AWNpcConfig.ACTION_RANGE.get()) && npc.tickCount >= tryAt) {
						npc.eatFrom(larder);
						tryAt = npc.tickCount + TRY_AGAIN;
						if (!npc.hungry()) {
							errand = Errand.BRING;
						}
					}
				}
				case BRING -> {
					show(NpcTask.WORK);
					if (store(shop.bring(), true)) {
						errand = Errand.FETCH;
					}
				}
				case FETCH -> {
					show(NpcTask.WORK);
					if (store(shop.fetch(), false)) {
						next(shop);
					}
				}
			}
		}

		/** @return true when that is done, or there is nothing to do */
		private boolean store(Shop.Store store, boolean bring) {
			if (store.pos() == null || store.moves().isEmpty()) {
				return true;
			}
			if (!walk(store.pos(), AWNpcConfig.ACTION_RANGE.get())) {
				return false;
			}
			IItemHandler backpack = npc.getMainHandItem().getCapability(Capabilities.ItemHandler.ITEM);
			IItemHandler block = npc.container(store.pos(), store.side());
			if (backpack != null && block != null) {
				if (bring) {
					Handover.bring(store, backpack, block, npc::spill);
				} else {
					Handover.fetch(store, backpack, block, npc::spill);
				}
				npc.swing(InteractionHand.MAIN_HAND);
			}
			return true;
		}

		@Override
		public void stop() {
			super.stop();
			show(null);
		}
	}

	/** Goes to the places of its work order, or else to the nearest one that needs somebody with such a tool, and hands over energy there. */
	static final class Work extends Walk {
		private static final int LOOK_EVERY = 200;
		private static final int WIDE = 40;
		private static final int HIGH = 20;
		@Nullable
		private BlockPos found;
		private int nextLook;
		private int busy;

		Work(HiredNpc npc) {
			super(npc);
		}

		private boolean ready() {
			return !npc.hungry() && !npc.shouldBeHome() && !npc.alarmed() && npc.workType() != null;
		}

		@Override
		public boolean canUse() {
			if (!ready()) {
				return false;
			}
			Orders.Work order = Orders.Work.read(npc.paper(HiredNpc.ORDERS));
			if (order != null) {
				found = null;
				return order.in(npc.level());
			}
			if (found == null && npc.tickCount >= nextLook) {
				nextLook = npc.tickCount + LOOK_EVERY;
				found = nearest();
			}
			return found != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		/** Among what is loaded. */
		@Nullable
		private BlockPos nearest() {
			BlockPos here = npc.blockPosition();
			BlockPos best = null;
			ServerLevel level = (ServerLevel) npc.level();
			for (int x = here.getX() - WIDE >> 4; x <= here.getX() + WIDE >> 4; x++) {
				for (int z = here.getZ() - WIDE >> 4; z <= here.getZ() + WIDE >> 4; z++) {
					LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
					for (BlockPos pos : chunk == null ? List.<BlockPos>of() : List.copyOf(chunk.getBlockEntities().keySet())) {
						if (Math.abs(pos.getX() - here.getX()) <= WIDE && Math.abs(pos.getZ() - here.getZ()) <= WIDE && Math.abs(pos.getY() - here.getY()) <= HIGH
								&& (best == null || pos.distSqr(here) < best.distSqr(here))) {
							IWorkSite site = npc.workSite(pos);
							if (site != null && site.hasWork()) {
								best = pos;
							}
						}
					}
				}
			}
			return best;
		}

		private boolean needed(BlockPos pos) {
			IWorkSite site = npc.workSite(pos);
			return site != null && site.hasWork();
		}

		private void next(Orders.Work order) {
			List<Orders.Place> places = order.places();
			int next = (npc.workIndex + 1) % places.size();
			if (order.turn() == Orders.Turn.NEED) {
				next = 0;
				for (int i = places.size() - 1; i >= 0; i--) {
					next = needed(places.get(i).pos()) ? i : next;
				}
			}
			npc.workIndex = next;
			npc.workTime = 0;
			busy = 0;
		}

		@Override
		public void tick() {
			npc.task(NpcTask.WORK, true);
			Orders.Work order = Orders.Work.read(npc.paper(HiredNpc.ORDERS));
			if (order != null && !order.in(npc.level())) {
				return;
			}
			if (order != null) {
				npc.workIndex = Math.floorMod(npc.workIndex, order.places().size());
			}
			BlockPos pos = order == null ? found : order.places().get(npc.workIndex).pos();
			if (pos == null) {
				return;
			}
			npc.getLookControl().setLookAt(Vec3.atCenterOf(pos));
			if (!walk(pos, AWNpcConfig.ACTION_RANGE.get())) {
				busy = 0;
				return;
			}
			boolean several = order != null && order.places().size() > 1;
			if (several && order.turn() == Orders.Turn.TIMED && ++npc.workTime > order.places().get(npc.workIndex).ticks()) {
				next(order);
				return;
			}
			IWorkSite site = npc.workSite(pos);
			if (site != null && site.hasWork() && busy % 10 == 0) {
				npc.swing(InteractionHand.MAIN_HAND);
			}
			if (++busy < AWNpcConfig.WORK_TICKS.get()) {
				return;
			}
			busy = 0;
			if (site != null && site.hasWork()) {
				site.addEnergyFromWorker(npc.effectiveness());
				npc.addExperience(AWNpcConfig.XP_PER_WORK.get());
			} else if (order == null) {
				found = null;
			} else if (several && order.turn() != Orders.Turn.TIMED) {
				next(order);
			}
		}

		@Override
		public void stop() {
			super.stop();
			busy = 0;
			npc.task(NpcTask.WORK, false);
		}
	}

	/** By day not too far from home, by night in a bed near it. */
	static final class GoHome extends Walk {
		private static final int BED_RANGE = 6;
		@Nullable
		private BlockPos bed;
		private int nextSearch;

		GoHome(HiredNpc npc) {
			super(npc);
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		private boolean wet() {
			return npc.kind() != HiredKind.COMBAT && npc.level().isRainingAt(npc.blockPosition());
		}

		@Override
		public boolean canUse() {
			BlockPos home = npc.home();
			return home != null && npc.getTarget() == null && (npc.isBedtime() || npc.level().isRaining() && npc.kind() != HiredKind.COMBAT && wet() || !home.closerToCenterThan(npc.position(), 50.0D));
		}

		@Override
		public boolean canContinueToUse() {
			BlockPos home = npc.home();
			return home != null && npc.getTarget() == null && (npc.isBedtime() || npc.level().isRaining() && npc.kind() != HiredKind.COMBAT || !home.closerToCenterThan(npc.position(), 20.0D));
		}

		@Override
		public void tick() {
			npc.task(NpcTask.HOME, true);
			if (npc.isSleeping()) {
				return;
			}
			if (!npc.isBedtime()) {
				walk(npc.home(), 3.0D);
				return;
			}
			if (bed == null && npc.tickCount >= nextSearch && npc.home().closerToCenterThan(npc.position(), 12.0D)) {
				nextSearch = npc.tickCount + 200;
				bed = BlockPos.betweenClosedStream(npc.home().offset(-BED_RANGE, -BED_RANGE, -BED_RANGE), npc.home().offset(BED_RANGE, BED_RANGE, BED_RANGE)).filter(this::free).map(BlockPos::immutable)
						.min(Comparator.comparingDouble(p -> p.distToCenterSqr(npc.position()))).orElse(null);
			}
			if (bed == null) {
				walk(npc.home(), 3.0D);
			} else if (!free(bed)) {
				bed = null;
			} else if (walk(bed, AWNpcConfig.ACTION_RANGE.get())) {
				npc.startSleeping(bed);
				npc.task(NpcTask.SLEEP, true);
			}
		}

		private boolean free(BlockPos pos) {
			BlockState state = npc.level().getBlockState(pos);
			return state.is(BlockTags.BEDS) && state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD && !state.getValue(BedBlock.OCCUPIED)
					&& Access.allows((ServerLevel) npc.level(), pos, npc.owner(), Access.Action.USE);
		}

		@Override
		public void stop() {
			super.stop();
			bed = null;
			if (npc.isSleeping()) {
				npc.stopSleeping();
			}
			npc.task(NpcTask.HOME, false);
			npc.task(NpcTask.SLEEP, false);
		}
	}

	/** Priests bring back the dead of their town hall, one at a time. */
	static final class Revive extends Walk {
		private static final int TIME = 50;
		private int praying;
		private int nextAt;

		Revive(HiredNpc npc) {
			super(npc);
		}

		@Override
		public boolean canUse() {
			if (npc.tickCount < nextAt) {
				return false;
			}
			nextAt = npc.tickCount + 100;
			TownHallBlockEntity hall = npc.townHall();
			return hall != null && hall.anybodyToRevive();
		}

		@Override
		public boolean canContinueToUse() {
			TownHallBlockEntity hall = npc.townHall();
			return hall != null && hall.anybodyToRevive();
		}

		@Override
		public void start() {
			super.start();
			praying = 0;
		}

		@Override
		public void tick() {
			npc.task(NpcTask.WORK, true);
			TownHallBlockEntity hall = npc.townHall();
			if (hall == null || !walk(hall.getBlockPos(), AWNpcConfig.ACTION_RANGE.get())) {
				return;
			}
			npc.getLookControl().setLookAt(Vec3.atCenterOf(hall.getBlockPos()));
			if (praying % 5 == 0) {
				npc.swing(InteractionHand.MAIN_HAND);
			}
			if (++praying >= TIME) {
				praying = 0;
				hall.revive(npc);
			}
		}

		@Override
		public void stop() {
			super.stop();
			npc.task(NpcTask.WORK, false);
		}
	}

	/** Attacks whoever hurts the owner or is hurt by the owner. */
	static final class HelpOwner extends TargetGoal {
		private final HiredNpc npc;
		private int hurt;
		private int struck;
		@Nullable
		private LivingEntity enemy;

		HelpOwner(HiredNpc npc) {
			super(npc, false);
			this.npc = npc;
			setFlags(EnumSet.of(Flag.TARGET));
		}

		private boolean suitable(@Nullable LivingEntity e) {
			return e != null && e.isAlive() && npc.canAttack(e) && npc.distanceTo(e) <= getFollowDistance();
		}

		@Override
		public boolean canUse() {
			Player boss = npc.owner() == null ? null : npc.level().getPlayerByUUID(npc.owner().id());
			if (boss == null) {
				return false;
			}
			if (boss.getLastHurtByMobTimestamp() != hurt && suitable(boss.getLastHurtByMob())) {
				hurt = boss.getLastHurtByMobTimestamp();
				enemy = boss.getLastHurtByMob();
				return true;
			}
			if (boss.getLastHurtMobTimestamp() != struck && suitable(boss.getLastHurtMob())) {
				struck = boss.getLastHurtMobTimestamp();
				enemy = boss.getLastHurtMob();
				return true;
			}
			return false;
		}

		@Override
		public void start() {
			npc.setTarget(enemy);
			super.start();
		}
	}
}
