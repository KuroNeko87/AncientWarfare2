package net.shadowmage.ancientwarfare.structure.gate;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import java.util.Locale;

/** The seven gates of 1.12.2. {@code legacyName} is what old templates call them. */
public enum GateType {
	VERTICAL_WOODEN("gate.verticalWooden", Motion.UP, true), VERTICAL_IRON("gate.verticalIron", Motion.UP, false), SINGLE_WOOD("gate.singleWood", Motion.SIDE, true), SINGLE_IRON("gate.singleIron", Motion.SIDE, false),
	DOUBLE_WOOD("gate.doubleWood", Motion.APART, true), DOUBLE_IRON("gate.doubleIron", Motion.APART, false), DRAWBRIDGE("gate.drawbridge", Motion.DOWN, true);

	public enum Motion { UP, SIDE, APART, DOWN }

	public final String legacyName;
	public final Motion motion;
	public final boolean wood;

	GateType(String legacyName, Motion motion, boolean wood) {
		this.legacyName = legacyName;
		this.motion = motion;
		this.wood = wood;
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Blocks, or degrees for the drawbridge, per tick. */
	public float speed() {
		return motion == Motion.DOWN ? 1.0F : 0.025F;
	}

	public SoundEvent moveSound() {
		return (wood ? AWStructureRegistries.WOODEN_GATE : AWStructureRegistries.IRON_GATE).get();
	}

	public SoundEvent breakSound() {
		return (wood ? AWStructureRegistries.WOODEN_GATE_BREAK : AWStructureRegistries.IRON_GATE_BREAK).get();
	}

	public SoundEvent hurtSound() {
		return wood ? SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR : SoundEvents.ZOMBIE_ATTACK_IRON_DOOR;
	}

	public static GateType byName(String name) {
		for (GateType type : values()) {
			if (type.key().equals(name) || type.legacyName.equals(name)) {
				return type;
			}
		}
		return VERTICAL_WOODEN;
	}
}
