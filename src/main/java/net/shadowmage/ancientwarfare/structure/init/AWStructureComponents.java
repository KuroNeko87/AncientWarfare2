package net.shadowmage.ancientwarfare.structure.init;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;

import java.util.Optional;
import java.util.function.UnaryOperator;

/** What the building tools remember. */
public final class AWStructureComponents {
	static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AncientWarfareStructure.MOD_ID);

	/** Where the building tool will place. Without a place it still knows how the last one was turned. */
	public record Placing(Optional<GlobalPos> at, Rotation rotation, boolean mirror) {
		public static final Placing NOWHERE = new Placing(Optional.empty(), Rotation.NONE, false);
		static final Codec<Placing> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.optionalFieldOf("at").forGetter(Placing::at),
				Rotation.CODEC.optionalFieldOf("rotation", Rotation.NONE).forGetter(Placing::rotation), Codec.BOOL.optionalFieldOf("mirror", false).forGetter(Placing::mirror)).apply(i, Placing::new));
	}

	/** Where a plan was shown last, and which way its owner looked. */
	public record Shown(GlobalPos at, Direction look) {
		static final Codec<Shown> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("at").forGetter(Shown::at), Direction.CODEC.fieldOf("look").forGetter(Shown::look)).apply(i, Shown::new));
	}

	/** What the scanner has marked so far. */
	public record Marked(ResourceKey<Level> dimension, Optional<BlockPos> from, Optional<BlockPos> to, Optional<BlockPos> entrance, Direction facing) {
		static final Codec<Marked> CODEC = RecordCodecBuilder.create(i -> i.group(Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Marked::dimension),
				BlockPos.CODEC.optionalFieldOf("from").forGetter(Marked::from), BlockPos.CODEC.optionalFieldOf("to").forGetter(Marked::to),
				BlockPos.CODEC.optionalFieldOf("entrance").forGetter(Marked::entrance), Direction.CODEC.optionalFieldOf("facing", Direction.SOUTH).forGetter(Marked::facing)).apply(i, Marked::new));
	}

	/** The building a tool or plan stands for. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> BUILDING = register("building", b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Placing>> PLACING = register("placing", b -> b.persistent(Placing.CODEC));
	/** The placement whose missing content the player has been told about. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ASKED = register("asked", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Shown>> SHOWN = register("shown", b -> b.persistent(Shown.CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Marked>> MARKED = register("marked", b -> b.persistent(Marked.CODEC));
	/** The answers on the scanner's screen. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> EXPORT_SETTINGS = register("export_settings", b -> b.persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC));
	/** The first corner of a gate. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> CORNER = register("corner", b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

	/** What the construction tool does, with what and where. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.shadowmage.ancientwarfare.structure.item.ConstructionToolItem.Settings>> CONSTRUCTION = register("construction",
			b -> b.persistent(net.shadowmage.ancientwarfare.structure.item.ConstructionToolItem.Settings.CODEC));

	private AWStructureComponents() {}

	private static <T> DeferredHolder<DataComponentType<?>, DataComponentType<T>> register(String name, UnaryOperator<DataComponentType.Builder<T>> settings) {
		return COMPONENTS.registerComponentType(name, settings);
	}
}
