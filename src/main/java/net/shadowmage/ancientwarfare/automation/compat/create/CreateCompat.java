package net.shadowmage.ancientwarfare.automation.compat.create;

import com.simibubi.create.api.stress.BlockStressValues;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;

/** Create 6. Nothing outside this package names it, and nobody comes here without it. */
public final class CreateCompat {
	/** Stress for each turn a minute. At 256 turns that is 2048, as much as four water wheels of Create give. */
	public static final double IMPACT = 8.0D;

	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, AncientWarfareAutomation.MOD_ID);

	public static final DeferredHolder<Block, CouplingBlock> COUPLING = BLOCKS.register("create_coupling", () -> new CouplingBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).noOcclusion()));
	private static final DeferredHolder<Item, Item> ITEM = ITEMS.register("create_coupling", () -> new BlockItem(COUPLING.get(), new Item.Properties()));
	@SuppressWarnings("DataFlowIssue") // no data fixer for this type
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CouplingBlockEntity>> COUPLING_ENTITY = ENTITIES.register("create_coupling", () -> BlockEntityType.Builder.of(CouplingBlockEntity::new, COUPLING.get()).build(null));

	private CreateCompat() {}

	public static void register(IEventBus bus) {
		BLOCKS.register(bus);
		ENTITIES.register(bus);
		ITEMS.register(bus);
		bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> BlockStressValues.IMPACTS.register(COUPLING.get(), () -> IMPACT)));
	}

	public static void show(Consumer<ItemLike> output) {
		output.accept(ITEM.get());
	}
}
