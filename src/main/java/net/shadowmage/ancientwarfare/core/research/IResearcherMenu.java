package net.shadowmage.ancientwarfare.core.research;

import javax.annotation.Nullable;
import java.util.UUID;

/** A menu that shows the research of whoever the inserted book belongs to. */
public interface IResearcherMenu {
	@Nullable
	UUID researcher();
}
