package net.shadowmage.ancientwarfare.automation.farm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Shears, milks, breeds, and culls what is too many, in this order. Which animals count as which is decided by entity tags. It knows nothing of how
 * animals of other mods work: it asks them what they eat and whether they would mate, and milks and shears them as a player with a bucket or shears would.
 */
public class AnimalFarmBlockEntity extends WorkSiteBlockEntity {
	/** In the order of the window. */
	public enum Kind {
		COWS, SHEEP, CHICKENS, PIGS;

		final TagKey<EntityType<?>> tag = TagKey.create(Registries.ENTITY_TYPE, AncientWarfareAutomation.id("livestock/" + name().toLowerCase(Locale.ROOT)));
		/** As in 1.12.2. */
		final String saved = "max" + name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
	}

	private record Pair(Animal a, Animal b) {}

	private static final int MOST = 64;
	/** What the animals leave that are being culled right now. Only the server thread comes here. */
	@Nullable
	private static Animal culled;
	private static final List<ItemStack> LEFT = new ArrayList<>();

	private final Map<Kind, Integer> limits = new EnumMap<>(Map.of(Kind.COWS, 6, Kind.SHEEP, 6, Kind.CHICKENS, 6, Kind.PIGS, 6));
	private final List<Animal> shear = new ArrayList<>();
	private final List<Animal> milk = new ArrayList<>();
	private final List<Pair> breed = new ArrayList<>();
	private final List<Animal> cull = new ArrayList<>();
	private int scan;

	public AnimalFarmBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareAutomation.ANIMAL_FARM_ENTITY.get(), pos, state);
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.FARMING;
	}

	@Override
	public boolean hasFields() {
		return false;
	}

	@Override
	protected boolean isPlant(ItemStack stack) {
		return stack.is(ItemTags.COW_FOOD) || stack.is(ItemTags.SHEEP_FOOD) || stack.is(ItemTags.CHICKEN_FOOD) || stack.is(ItemTags.PIG_FOOD) || stack.is(AncientWarfareAutomation.ANIMAL_FOOD);
	}

	private static boolean isShears(ItemStack stack) {
		return stack.canPerformAction(ItemAbilities.SHEARS_HARVEST);
	}

	private static boolean isBucket(ItemStack stack) {
		return stack.is(Items.BUCKET);
	}

	@Override
	protected boolean isTool(ItemStack stack) {
		return isBucket(stack) || isShears(stack);
	}

	@Override
	protected int gatherEvery() {
		return 128;
	}

	@Override
	protected boolean gathers(ItemStack stack) {
		return AWAutomationConfig.ANIMAL_PICKUPS.get().stream().anyMatch(s -> s.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(s.substring(1)))) : stack.getItemHolder().is(ResourceLocation.parse(s)));
	}

	// ---- looking

	@Override
	protected void areaChanged() {
		shear.clear();
		milk.clear();
		breed.clear();
		cull.clear();
		scan = 0;
	}

	@Override
	protected void watch(ServerLevel level) {
		if (scan-- > 0) {
			return;
		}
		areaChanged();
		scan = 200;
		Map<Kind, List<Animal>> all = new EnumMap<>(Kind.class);
		for (Animal animal : level.getEntitiesOfClass(Animal.class, AABB.encapsulatingFullBlocks(min(), max()), a -> a.isAlive() && !a.isBaby())) {
			for (Kind kind : Kind.values()) {
				if (animal.getType().is(kind.tag)) {
					if (may(animal.blockPosition())) {
						all.computeIfAbsent(kind, k -> new ArrayList<>()).add(animal);
					}
					break;
				}
			}
		}
		milk.addAll(all.getOrDefault(Kind.COWS, List.of()));
		for (Animal sheep : all.getOrDefault(Kind.SHEEP, List.of())) {
			if (!(sheep instanceof IShearable s) || s.isShearable(null, new ItemStack(Items.SHEARS), level, sheep.blockPosition())) {
				shear.add(sheep);
			}
		}
		all.forEach((kind, animals) -> {
			pair(animals);
			chooseToCull(animals, animals.size() - limits.get(kind));
		});
	}

	private void pair(List<Animal> animals) {
		List<Animal> left = new ArrayList<>(animals);
		left.removeIf(a -> !readyToBreed(a));
		while (left.size() > 1) {
			Animal one = left.removeFirst();
			for (Iterator<Animal> it = left.iterator(); it.hasNext(); ) {
				Animal other = it.next();
				if (wouldMate(one, other)) {
					breed.add(new Pair(one, other));
					it.remove();
					break;
				}
			}
		}
	}

	private static boolean readyToBreed(Animal a) {
		return a.isAlive() && a.getAge() == 0 && a.canFallInLove();
	}

	/** Animals of other mods may be male and female, or may be of kinds that do not mix. They say so only when they are in love. */
	private static boolean wouldMate(Animal a, Animal b) {
		int loveA = a.getInLoveTime();
		int loveB = b.getInLoveTime();
		a.setInLoveTime(600);
		b.setInLoveTime(600);
		boolean mate = a.canMate(b) || b.canMate(a);
		a.setInLoveTime(loveA);
		b.setInLoveTime(loveB);
		return mate;
	}

	private static boolean hasPair(Collection<Animal> animals, @Nullable Animal without) {
		return animals.stream().filter(a -> a != without).anyMatch(a -> animals.stream().anyMatch(b -> b != a && b != without && wouldMate(a, b)));
	}

	/** Those with a name are somebody's. Of the others, first those without whom the rest can still have young. */
	private void chooseToCull(List<Animal> animals, int many) {
		if (many <= 0) {
			return;
		}
		List<Animal> kept = new ArrayList<>(animals);
		List<Animal> last = new ArrayList<>();
		for (Animal a : animals) {
			if (many == 0) {
				return;
			}
			if (!mayCull(a)) {
				continue;
			}
			if (hasPair(kept, null) && !hasPair(kept, a)) {
				last.add(a);
				continue;
			}
			kept.remove(a);
			cull.add(a);
			many--;
		}
		cull.addAll(last.subList(0, Math.min(many, last.size())));
	}

	private static boolean mayCull(Animal a) {
		return a.isAlive() && !a.isBaby() && !a.isInLove() && !a.hasCustomName() && !a.isVehicle() && !a.isPassenger();
	}

	// ---- doing

	@Nullable
	@Override
	protected Job next() {
		boolean room = hasRoom(); // nobody knows before how much an animal gives
		return room && !shear.isEmpty() && find(tools, AnimalFarmBlockEntity::isShears) >= 0 ? new Job(1.0D, this::shear)
				: room && !milk.isEmpty() && find(tools, AnimalFarmBlockEntity::isBucket) >= 0 ? new Job(1.0D, this::milk)
				: breed.stream().anyMatch(p -> food(p) != null) ? new Job(1.0D, this::breed)
				: room && !cull.isEmpty() ? new Job(1.0D, this::cull) : null;
	}

	/** Holds one thing against the animal as its owner would, with all that other mods have to say about it. @return what is then in the hand */
	private ItemStack use(ServerLevel level, Animal animal, ItemStack with) {
		FakePlayer player = hand(level);
		player.setPos(animal.position());
		player.setItemInHand(InteractionHand.MAIN_HAND, with);
		if (AWAutomationConfig.BREAK_EVENTS.get()) {
			player.interactOn(animal, InteractionHand.MAIN_HAND);
		} else {
			animal.interact(player, InteractionHand.MAIN_HAND);
		}
		player.stopRiding();
		ItemStack now = player.getItemInHand(InteractionHand.MAIN_HAND);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		return now;
	}

	/** Whoever is not ready is left out until the next look around. Shears do not wear, as in 1.12.2. */
	private boolean shear(ServerLevel level) {
		ItemStack shears = tools.getStackInSlot(find(tools, AnimalFarmBlockEntity::isShears)).copy();
		while (!shear.isEmpty()) {
			Animal sheep = shear.removeFirst();
			BlockPos at = sheep.blockPosition();
			if (!sheep.isAlive() || sheep.isBaby() || !may(at)) {
				continue;
			}
			List<ItemStack> goods;
			if (sheep instanceof IShearable s) {
				goods = s.isShearable(null, shears, level, at) ? new ArrayList<>(s.onSheared(null, shears, level, at)) : List.of();
			} else {
				Collection<ItemEntity> before = sheep.captureDrops(new ArrayList<>());
				try {
					use(level, sheep, shears.copy());
				} finally {
					goods = new ArrayList<>(sheep.captureDrops(before).stream().map(ItemEntity::getItem).toList());
				}
			}
			goods.removeIf(ItemStack::isEmpty);
			if (!goods.isEmpty()) {
				store(level, worldPosition, goods);
				return true;
			}
		}
		return false;
	}

	/** One try in four succeeds, whatever the number of cows. In 1.12.2 one cow alone never gave milk. */
	private boolean milk(ServerLevel level) {
		if (level.random.nextInt(4) != 0) {
			return false;
		}
		while (!milk.isEmpty()) {
			Animal cow = milk.get(level.random.nextInt(milk.size()));
			if (cow.isAlive() && may(cow.blockPosition())) {
				ItemStack got = use(level, cow, new ItemStack(Items.BUCKET));
				if (!got.isEmpty() && !isBucket(got)) {
					tools.extractItem(find(tools, AnimalFarmBlockEntity::isBucket), 1, false);
					level.playSound(null, cow, SoundEvents.COW_MILK, SoundSource.NEUTRAL, 1.0F, 1.0F);
					store(level, worldPosition, List.of(got));
					return true;
				}
			}
			milk.remove(cow);
		}
		return false;
	}

	/** Two of the same that both eat. */
	@Nullable
	private ItemStack food(Pair pair) {
		for (int i = 0; i < plants.getSlots(); i++) {
			ItemStack stack = plants.getStackInSlot(i);
			if (!stack.isEmpty() && pair.a.isFood(stack) && pair.b.isFood(stack) && java.util.stream.IntStream.range(0, plants.getSlots()).mapToObj(plants::getStackInSlot).filter(s -> ItemStack.isSameItemSameComponents(s, stack)).mapToInt(ItemStack::getCount).sum() > 1) {
				return stack.copy();
			}
		}
		return null;
	}

	private boolean breed(ServerLevel level) {
		for (Iterator<Pair> it = breed.iterator(); it.hasNext(); ) {
			Pair pair = it.next();
			ItemStack food = food(pair);
			if (food == null) {
				continue;
			}
			it.remove();
			if (readyToBreed(pair.a) && readyToBreed(pair.b) && may(pair.a.blockPosition()) && may(pair.b.blockPosition())) {
				pair.a.setInLove(null);
				pair.b.setInLove(null);
				for (int i = 0, left = 2; i < plants.getSlots() && left > 0; i++) {
					if (ItemStack.isSameItemSameComponents(plants.getStackInSlot(i), food)) {
						left -= plants.extractItem(i, left, false).getCount();
					}
				}
				return true;
			}
		}
		return false;
	}

	private boolean cull(ServerLevel level) {
		while (!cull.isEmpty()) {
			Animal animal = cull.removeFirst();
			if (!mayCull(animal) || !may(animal.blockPosition())) {
				continue;
			}
			LEFT.clear();
			List<ItemEntity> early = new ArrayList<>(); // some mods let go of things before the game asks for the drops
			animal.captureDrops(early);
			culled = animal;
			try {
				animal.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
			} finally {
				culled = null;
				animal.captureDrops(null);
			}
			early.stream().map(ItemEntity::getItem).filter(s -> !s.isEmpty()).forEach(LEFT::add);
			if (animal.isAlive()) {
				continue;
			}
			int fortune = SiteUpgrade.fortune(upgrades());
			LEFT.forEach(s -> s.setCount(Math.min(s.getMaxStackSize(), s.getCount() + level.random.nextInt(fortune + 1))));
			store(level, worldPosition, new ArrayList<>(LEFT));
			LEFT.clear();
			return true;
		}
		return false;
	}

	/** Heard last, so that what other mods add or take is counted. */
	public static void drops(LivingDropsEvent event) {
		Entity dead = event.getEntity();
		if (dead == culled && dead != null) {
			event.getDrops().stream().map(ItemEntity::getItem).filter(s -> !s.isEmpty()).forEach(LEFT::add);
			event.setCanceled(true);
		}
	}

	// ---- what the owner sets

	@Override
	public List<Setting> settings() {
		return Arrays.stream(Kind.values()).map(k -> new Setting(k.name().toLowerCase(Locale.ROOT), limits.get(k), true)).toList();
	}

	@Override
	protected void set(int setting, boolean up) {
		limits.merge(Kind.values()[setting], up ? 1 : -1, (a, b) -> Math.clamp(a + b, 0, MOST));
		cull.clear();
		scan = 0;
	}

	@Override
	protected void writeOwn(CompoundTag tag) {
		limits.forEach((k, v) -> tag.putInt(k.saved, v));
	}

	@Override
	protected void readOwn(CompoundTag tag) {
		for (Kind k : Kind.values()) {
			if (tag.contains(k.saved)) {
				limits.put(k, Math.clamp(tag.getInt(k.saved), 0, MOST));
			}
		}
	}
}
