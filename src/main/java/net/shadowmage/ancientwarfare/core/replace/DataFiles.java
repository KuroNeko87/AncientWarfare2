package net.shadowmage.ancientwarfare.core.replace;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.common.conditions.ICondition;

/** What all of this mod's own datapack files have in common. */
public final class DataFiles {
	/** Each of these files may have conditions, the way recipes have them. */
	public static final String CONDITIONS = ConditionalOps.DEFAULT_CONDITIONS_KEY;

	private DataFiles() {}

	/** Whether the conditions of this file hold; a file without any always counts. */
	public static boolean active(JsonElement file, String what, ICondition.IContext context) {
		JsonObject json = GsonHelper.convertToJsonObject(file, what);
		return ICondition.conditionsMatched(new ConditionalOps<>(RegistryAccess.EMPTY.createSerializationContext(JsonOps.INSTANCE), context), json);
	}
}
