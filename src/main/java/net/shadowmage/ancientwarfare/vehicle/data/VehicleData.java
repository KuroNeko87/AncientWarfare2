package net.shadowmage.ancientwarfare.vehicle.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** What the item of a vehicle knows. @param health what is left of it, if it is damaged */
public record VehicleData(ResourceLocation kind, int level, Optional<Float> health) {
	public static final Codec<VehicleData> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceLocation.CODEC.fieldOf("kind").forGetter(VehicleData::kind), Codec.intRange(0, 127).optionalFieldOf("level", 0).forGetter(VehicleData::level),
			Codec.floatRange(0.0F, Float.MAX_VALUE).optionalFieldOf("health").forGetter(VehicleData::health)).apply(i, VehicleData::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, VehicleData> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, VehicleData::kind, ByteBufCodecs.VAR_INT, VehicleData::level,
			ByteBufCodecs.FLOAT.apply(ByteBufCodecs::optional), VehicleData::health, VehicleData::new);
}
