package net.shadowmage.ancientwarfare.core.init;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

import java.util.UUID;

/** What items of Core remember. */
public final class AWComponents {
	static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AncientWarfareCore.MOD_ID);

	/** Whose research a book opens. The name is only for reading. */
	public record Researcher(UUID id, String name) {
		static final Codec<Researcher> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(Researcher::id),
				Codec.STRING.optionalFieldOf("name", "").forGetter(Researcher::name)).apply(i, Researcher::new));
		static final StreamCodec<RegistryFriendlyByteBuf, Researcher> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Researcher::id, ByteBufCodecs.STRING_UTF8, Researcher::name, Researcher::new);
	}

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Researcher>> RESEARCHER = COMPONENTS.registerComponentType("researcher",
			b -> b.persistent(Researcher.CODEC).networkSynchronized(Researcher.STREAM_CODEC));
	/** What a research note tells. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> RESEARCH = COMPONENTS.registerComponentType("research",
			b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
	/** On a hammer: it works instead of turning blocks. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> WORK_MODE = COMPONENTS.registerComponentType("work_mode",
			b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

	/** How the info tool speaks. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.shadowmage.ancientwarfare.core.item.InfoToolItem.Mode>> INFO_MODE = COMPONENTS.registerComponentType("info_mode",
			b -> b.persistent(net.minecraft.util.StringRepresentable.fromEnum(net.shadowmage.ancientwarfare.core.item.InfoToolItem.Mode::values)));

	private AWComponents() {}
}
