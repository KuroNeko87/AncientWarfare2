package net.shadowmage.ancientwarfare.automation.mail;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.core.access.Owner;

/** Knows which mailboxes have which name, and holds the mail that is on its way. One for the whole server, saved with the overworld. */
public final class PostOffice extends SavedData {
	private static final String FILE = "ancientwarfare_mail";
	/** More than that under way to one name, and senders keep the rest: a hopper must not fill the file of the world. */
	public static final int MOST = 1024;
	public static final int LONGEST = 32;
	/** Stands for the names that everybody sees. */
	private static final UUID PUBLIC = Util.NIL_UUID;

	private static final class Parcel {
		private final ItemStack stack;
		/** As saved, if its item does not exist at present. */
		@Nullable
		private final CompoundTag unknown;
		@Nullable
		private final GlobalPos from;
		private final long sent;

		private Parcel(ItemStack stack, @Nullable CompoundTag unknown, @Nullable GlobalPos from, long sent) {
			this.stack = stack;
			this.unknown = unknown;
			this.from = from;
			this.sent = sent;
		}
	}

	private static final class Address {
		private final Set<GlobalPos> boxes = new HashSet<>();
		private final List<Parcel> mail = new ArrayList<>();
	}

	private final Map<UUID, Map<String, Address>> names = new HashMap<>();
	private long now;

	public static PostOffice of(MinecraftServer server) {
		PostOffice office = server.overworld().getDataStorage().computeIfAbsent(new Factory<>(PostOffice::new, PostOffice::load), FILE);
		office.now = server.overworld().getGameTime();
		return office;
	}

	/** What a player types, without what cannot be shown. */
	public static String clean(String name) {
		String s = StringUtil.filterText(name).strip();
		return s.substring(0, Math.min(LONGEST, s.length())).strip();
	}

	private static UUID key(@Nullable Owner circle) {
		return circle == null ? PUBLIC : circle.id();
	}

	@Nullable
	private Address address(@Nullable Owner circle, String name) {
		return names.getOrDefault(key(circle), Map.of()).get(name);
	}

	/** In alphabetical order. */
	public List<String> names(@Nullable Owner circle) {
		return List.copyOf(names.getOrDefault(key(circle), Map.of()).keySet());
	}

	void join(@Nullable Owner circle, String name, GlobalPos box) {
		if (names.computeIfAbsent(key(circle), k -> new TreeMap<>()).computeIfAbsent(name, k -> new Address()).boxes.add(box)) {
			setDirty();
		}
	}

	/** A name nobody bears and nobody writes to any more is forgotten. */
	void leave(@Nullable Owner circle, String name, GlobalPos box) {
		Address a = address(circle, name);
		if (a != null && a.boxes.remove(box)) {
			tidy(circle, name, a);
			setDirty();
		}
	}

	private void tidy(@Nullable Owner circle, String name, Address a) {
		if (a.boxes.isEmpty() && a.mail.isEmpty()) {
			Map<String, Address> all = names.get(key(circle));
			all.remove(name);
			if (all.isEmpty()) {
				names.remove(key(circle));
			}
		}
	}

	boolean accepts(@Nullable Owner circle, String name) {
		Address a = address(circle, name);
		return a != null && !a.boxes.isEmpty() && a.mail.size() < MOST;
	}

	public int underWay(@Nullable Owner circle, String name) {
		Address a = address(circle, name);
		return a == null ? 0 : a.mail.size();
	}

	public void post(@Nullable Owner circle, String name, ItemStack stack, GlobalPos from) {
		address(circle, name).mail.add(new Parcel(stack, null, from, now));
		setDirty();
	}

	/** In ticks. */
	private static long travel(@Nullable GlobalPos from, GlobalPos to) {
		if (from == null || from.dimension() != to.dimension()) {
			return AWAutomationConfig.MAIL_DIMENSION.get();
		}
		return (long) (Math.sqrt(from.pos().distSqr(to.pos())) * AWAutomationConfig.MAIL_BLOCK.get());
	}

	/** Puts one stack into the box, the oldest that is due and fits. A rest stays under way. */
	void deliver(@Nullable Owner circle, String name, GlobalPos box, IItemHandler into) {
		Address a = address(circle, name);
		if (a == null || a.mail.isEmpty()) {
			return;
		}
		for (Iterator<Parcel> it = a.mail.iterator(); it.hasNext(); ) {
			Parcel p = it.next();
			if (p.unknown != null || now - p.sent < travel(p.from, box) && now >= p.sent) {
				continue;
			}
			int before = p.stack.getCount();
			ItemStack rest = ItemHandlerHelper.insertItemStacked(into, p.stack.copy(), false);
			if (rest.getCount() == before) {
				continue;
			}
			p.stack.setCount(rest.getCount());
			if (rest.isEmpty()) {
				it.remove();
				tidy(circle, name, a);
			}
			setDirty();
			return;
		}
	}

	// ---- saving

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag circles = new ListTag();
		names.forEach((id, all) -> {
			ListTag list = new ListTag();
			all.forEach((name, a) -> {
				CompoundTag t = new CompoundTag();
				t.putString("name", name);
				ListTag boxes = new ListTag();
				a.boxes.forEach(b -> GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, b).ifSuccess(boxes::add));
				t.put("boxes", boxes);
				ListTag mail = new ListTag();
				for (Parcel p : a.mail) {
					CompoundTag m = new CompoundTag();
					m.put("item", p.unknown != null ? p.unknown.copy() : p.stack.save(registries));
					m.putLong("sent", p.sent);
					if (p.from != null) {
						GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, p.from).ifSuccess(f -> m.put("from", f));
					}
					mail.add(m);
				}
				t.put("mail", mail);
				list.add(t);
			});
			CompoundTag t = new CompoundTag();
			t.putUUID("owner", id);
			t.put("names", list);
			circles.add(t);
		});
		tag.put("circles", circles);
		return tag;
	}

	public static PostOffice load(CompoundTag tag, HolderLookup.Provider registries) {
		PostOffice office = new PostOffice();
		for (Tag c : tag.getList("circles", Tag.TAG_COMPOUND)) {
			CompoundTag circle = (CompoundTag) c;
			Map<String, Address> all = office.names.computeIfAbsent(circle.getUUID("owner"), k -> new TreeMap<>());
			for (Tag n : circle.getList("names", Tag.TAG_COMPOUND)) {
				CompoundTag t = (CompoundTag) n;
				Address a = all.computeIfAbsent(t.getString("name"), k -> new Address());
				for (Tag b : t.getList("boxes", Tag.TAG_COMPOUND)) {
					GlobalPos.CODEC.parse(NbtOps.INSTANCE, b).ifSuccess(a.boxes::add);
				}
				for (Tag m : t.getList("mail", Tag.TAG_COMPOUND)) {
					CompoundTag p = (CompoundTag) m;
					CompoundTag item = p.getCompound("item");
					ItemStack stack = ItemStack.parseOptional(registries, item);
					a.mail.add(new Parcel(stack, stack.isEmpty() ? item : null, p.contains("from") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, p.get("from")).result().orElse(null) : null, p.getLong("sent")));
				}
			}
		}
		return office;
	}
}
