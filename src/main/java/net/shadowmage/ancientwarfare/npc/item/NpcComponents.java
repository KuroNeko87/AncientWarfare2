package net.shadowmage.ancientwarfare.npc.item;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;

import java.util.List;
import java.util.function.UnaryOperator;

/** What coins, contracts, orders and batons remember. Datapacks can name these in recipes, loot and trades. */
public final class NpcComponents {
	private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AncientWarfareNpc.MOD_ID);

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<CoinItem.Metal>> METAL = register("metal", b -> b.persistent(StringRepresentable.fromEnum(CoinItem.Metal::values))
			.networkSynchronized(ByteBufCodecs.idMapper(i -> CoinItem.Metal.values()[i], CoinItem.Metal::ordinal)));
	/** Whom a contract hires. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<HiredKind>> KIND = register("npc_kind", b -> b.persistent(StringRepresentable.fromEnum(HiredKind::values))
			.networkSynchronized(ByteBufCodecs.idMapper(i -> HiredKind.values()[i], HiredKind::ordinal)));
	/** A person who was packed up, with everything they carry. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> PORTRAIT = register("npc_portrait", b -> b.persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Orders.Patrol>> PATROL = register("patrol", b -> b.persistent(Orders.Patrol.CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Orders.Upkeep>> UPKEEP = register("upkeep", b -> b.persistent(Orders.Upkeep.CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Orders.Work>> WORK = register("work", b -> b.persistent(Orders.Work.CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Route>> ROUTE = register("route", b -> b.persistent(Route.CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Shop>> SHOP = register("shop", b -> b.persistent(Shop.CODEC));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<CommandBatonItem.Mode>> BATON_MODE = register("baton_mode", b -> b.persistent(StringRepresentable.fromEnum(CommandBatonItem.Mode::values))
			.networkSynchronized(ByteBufCodecs.idMapper(i -> CommandBatonItem.Mode.values()[i], CommandBatonItem.Mode::ordinal)));
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<CommandBatonItem.Member>>> BATON_GROUP = register("baton_group", b -> b.persistent(CommandBatonItem.Member.CODEC.sizeLimitedListOf(CommandBatonItem.MAX_GROUP))
			.networkSynchronized(CommandBatonItem.Member.STREAM_CODEC.apply(ByteBufCodecs.list(CommandBatonItem.MAX_GROUP))));

	private NpcComponents() {}

	public static void register(IEventBus bus) {
		COMPONENTS.register(bus);
	}

	private static <T> DeferredHolder<DataComponentType<?>, DataComponentType<T>> register(String name, UnaryOperator<DataComponentType.Builder<T>> settings) {
		return COMPONENTS.registerComponentType(name, settings);
	}
}
