package net.shadowmage.ancientwarfare.automation.mail;

import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;

public final class Mailboxes {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, AncientWarfareAutomation.MOD_ID);

	public static final DeferredHolder<Block, Block> MAILBOX = BLOCKS.register("mailbox", () -> new MailboxBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.METAL)));
	private static final DeferredHolder<Item, Item> ITEM = ITEMS.register("mailbox", () -> new BlockItem(MAILBOX.get(), new Item.Properties()));
	@SuppressWarnings("DataFlowIssue") // no data fixer for this type
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MailboxBlockEntity>> MAILBOX_ENTITY = ENTITIES.register("mailbox", () -> BlockEntityType.Builder.of(MailboxBlockEntity::new, MAILBOX.get()).build(null));
	public static final DeferredHolder<MenuType<?>, MenuType<MailboxMenu>> MAILBOX_MENU = MENUS.register("mailbox", () -> IMenuTypeExtension.create(MailboxMenu::new));

	private Mailboxes() {}

	public static void register(IEventBus bus) {
		BLOCKS.register(bus);
		ENTITIES.register(bus);
		ITEMS.register(bus);
		MENUS.register(bus);
		bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MAILBOX_ENTITY.get(), (box, side) -> box.through(side)));
	}

	public static void show(Consumer<ItemLike> output) {
		output.accept(ITEM.get());
	}
}
