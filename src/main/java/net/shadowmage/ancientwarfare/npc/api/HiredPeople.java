package net.shadowmage.ancientwarfare.npc.api;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.person.People;

import java.util.Optional;
import java.util.UUID;

/**
 * For other mods: who a hired NPC is. Names and meaning of these methods stay as they are; everything outside this package may change.
 * <p>
 * The UUID of a person stays the same through packing, revival, a new owner, a new name and other dimensions. The UUID of the entity does not.
 * Remember people by their person UUID, and ask {@link #mayCommand} each time before telling them anything: owners change. The full contract is in
 * docs/hired-people.md. Except for {@link #personOf}, call this on the server thread only.
 */
public final class HiredPeople {
	private HiredPeople() {}

	/** Who that is. Empty for everybody who is not a hired NPC. Also known on the client. */
	public static Optional<UUID> personOf(Entity entity) {
		return entity instanceof HiredNpc npc ? Optional.ofNullable(npc.person()) : Optional.empty();
	}

	/** Who is packed up in a contract. Empty for blank contracts, other items, and people packed up before they had an identity. */
	public static Optional<UUID> personIn(ItemStack contract) {
		return Optional.ofNullable(NpcContractItem.person(contract));
	}

	/** The loaded body of a person in any dimension. Empty if far away, packed up, fallen or lost. Never loads a chunk. */
	public static Optional<LivingEntity> find(MinecraftServer server, UUID person) {
		return Optional.ofNullable(People.find(server, person));
	}

	/** What is known about somebody. {@link #UNKNOWN} also for people who were packed up or died before alpha 13, and for ids of nobody. */
	public enum Whereabouts {
		/** In the world and loaded, in any dimension. */
		LOADED,
		/** In the world, but the place is not loaded. */
		ASLEEP,
		/** In a contract. What became of the contract nobody knows. */
		PACKED,
		/** Dead, but a town hall has the name and a priest can bring them back. */
		FALLEN,
		/** Dead for good. */
		DEAD,
		UNKNOWN
	}

	/** Never loads a chunk. */
	public static Whereabouts whereabouts(MinecraftServer server, UUID person) {
		if (People.find(server, person) != null) {
			return Whereabouts.LOADED;
		}
		People people = People.of(server);
		if (people.body(person) != null) {
			return Whereabouts.ASLEEP;
		}
		People.Gone gone = people.gone(person);
		return gone == null ? Whereabouts.UNKNOWN : Whereabouts.valueOf(gone.name());
	}

	/** The player for whom that NPC works now. */
	public static Optional<UUID> ownerOf(Entity entity) {
		return entity instanceof HiredNpc npc && npc.owner() != null ? Optional.of(npc.owner().id()) : Optional.empty();
	}

	/** Whether the player may give that NPC orders at this moment, by its present owner and the teams. False if that cannot be found out. */
	public static boolean mayCommand(Entity entity, Player player) {
		return entity instanceof HiredNpc npc && npc.mayCommand(player);
	}
}
