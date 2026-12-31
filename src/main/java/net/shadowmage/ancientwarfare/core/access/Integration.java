package net.shadowmage.ancientwarfare.core.access;

import net.neoforged.fml.ModList;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;

import javax.annotation.Nullable;
import java.util.Locale;

/** Everything of other mods that this one uses while it runs, each with one switch in ancientwarfare-core-server.toml. */
public enum Integration {
	SCOREBOARD_TEAMS(null, false, "Teams of the /team command count as teams"),
	FTB_TEAMS("ftbteams", false, "Members of an FTB team may command each other's people, allies are not attacked"),
	FTB_CHUNKS("ftbchunks", true, "People and machines do in a claim only what the claim allows their owner"),
	OPEN_PARTIES("openpartiesandclaims", false, "Parties and allied parties of Open Parties and Claims, like FTB Teams"),
	OPEN_CLAIMS("openpartiesandclaims", true, "Claims of Open Parties and Claims, like FTB Chunks"),
	BETTER_COMBAT("bettercombat", false, "NPCs swing weapons with its animations, reach and pace"),
	IRONS_SPELLS("irons_spellbooks", false, "Creatures and NPCs with spells cast them"),
	SPELL_ENGINE("spell_engine", false, "The same for the spells of Spell Engine and the mods built on it. Used where Iron's Spells has none"),
	LOOTR("lootr", false, "Loot chests of buildings are handed to Lootr, and per-player loot follows it"),
	DYNAMIC_TREES("dynamictrees", false, "Tree farms fell its trees as a whole and plant its seeds, fruit farms pick its fruit. Off: they leave them alone"),
	SERENE_SEASONS("sereneseasons", false, "Work sites plant and fertilize only what grows in the season");

	public enum Mode {
		/** Used if the mod is installed. */
		AUTO,
		/** The same, but a missing or unusable mod is reported as an error. */
		ON,
		OFF
	}

	public enum State { ACTIVE, ABSENT, OFF, FAILED }

	@Nullable
	public final String mod;
	/** The mod protects land, so switching it off here must not open that land. */
	public final boolean protects;
	public final String purpose;
	@Nullable
	private String failure;

	Integration(@Nullable String mod, boolean protects, String purpose) {
		this.mod = mod;
		this.protects = protects;
		this.purpose = purpose;
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	public boolean installed() {
		return mod == null || ModList.get().isLoaded(mod);
	}

	public Mode mode() {
		return AWCoreConfig.SPEC.isLoaded() ? AWCoreConfig.INTEGRATIONS.get(this).get() : Mode.AUTO;
	}

	public State state() {
		return !installed() ? State.ABSENT : mode() == Mode.OFF ? State.OFF : failure != null ? State.FAILED : State.ACTIVE;
	}

	public boolean active() {
		return state() == State.ACTIVE;
	}

	/** Said once in the log, and from then on in the status command. */
	public void failed(Throwable why) {
		String text = why.getClass().getSimpleName() + (why.getMessage() == null ? "" : ": " + why.getMessage());
		if (!text.equals(failure)) {
			AncientWarfareCore.LOG.error("The integration '{}' with {} {} does not work{}", key(), mod, version(), protects ? "; people and machines touch nothing until it does" : "", why);
		}
		failure = text;
	}

	/** It answered again. */
	public void works() {
		failure = null;
	}

	@Nullable
	public String failure() {
		return failure;
	}

	public String version() {
		return mod == null ? "" : ModList.get().getModContainerById(mod).map(c -> c.getModInfo().getVersion().toString()).orElse("");
	}

	/** Those that somebody insists on but that cannot work. */
	public static void check() {
		for (Integration i : values()) {
			if (i.mode() == Mode.ON && i.state() == State.ABSENT) {
				AncientWarfareCore.LOG.error("The integration '{}' is ON in ancientwarfare-core-server.toml, but {} is not installed", i.key(), i.mod);
			}
			if (i.protects && i.state() == State.OFF) {
				AncientWarfareCore.LOG.warn("The integration '{}' is OFF although {} is installed. Nobody can say whose land is whose, so people and machines touch no block", i.key(), i.mod);
			}
		}
	}
}
