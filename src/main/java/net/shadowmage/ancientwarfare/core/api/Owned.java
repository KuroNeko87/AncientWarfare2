package net.shadowmage.ancientwarfare.core.api;

import javax.annotation.Nullable;
import net.shadowmage.ancientwarfare.core.access.Owner;

/** A block entity that belongs to somebody. People of other owners keep their hands off it, wherever it stands. */
public interface Owned {
	/** Null for what came with a building: that is everybody's. */
	@Nullable
	Owner owner();
}
