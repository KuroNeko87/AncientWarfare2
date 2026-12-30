package net.shadowmage.ancientwarfare.structure.block;

import java.util.Map;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Item of a block that comes in several looks. The look is kept as block state data, which vanilla applies when the block is placed. */
public class DecorItem extends BlockItem {
	public DecorItem(Block block, Properties properties) {
		super(block, properties);
	}

	/** The property that tells one item from another, if there is one. */
	@Nullable
	static Property<?> kind(Block block) {
		for (Property<?> p : block.getStateDefinition().getProperties()) {
			if (p.getName().equals("variant") || p == DecorProperties.SIZE) {
				return p;
			}
		}
		return null;
	}

	public static ItemStack of(Block block, String look) {
		ItemStack stack = new ItemStack(block);
		Property<?> kind = kind(block);
		if (kind != null) {
			stack.set(DataComponents.BLOCK_STATE, new BlockItemStateProperties(Map.of(kind.getName(), look)));
		}
		return stack;
	}

	private static <T extends Comparable<T>> List<String> values(Property<T> property) {
		return property.getPossibleValues().stream().map(property::getName).toList();
	}

	/** Position of the item's look in the list of looks; the item model uses it. */
	public static int index(ItemStack stack) {
		Property<?> kind = stack.getItem() instanceof BlockItem item ? kind(item.getBlock()) : null;
		return kind == null ? 0 : Math.max(0, values(kind).indexOf(look(stack, kind)));
	}

	private static String look(ItemStack stack, Property<?> kind) {
		return stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).properties().getOrDefault(kind.getName(), "");
	}

	/** For the creative tab. */
	public List<ItemStack> looks() {
		Property<?> kind = kind(getBlock());
		if (kind == null) {
			return List.of(new ItemStack(this));
		}
		List<ItemStack> out = new ArrayList<>();
		for (String look : values(kind)) {
			if (kind != DecorProperties.TOTEM_PART || DecorProperties.TOTEM_PART.getValue(look).orElseThrow().sold()) {
				out.add(of(getBlock(), look));
			}
		}
		return out;
	}

	@Override
	public Component getName(ItemStack stack) {
		Property<?> kind = kind(getBlock());
		String look = kind == null ? "" : look(stack, kind);
		if (look.isEmpty()) {
			return super.getName(stack);
		}
		Component name = Character.isDigit(look.charAt(0)) ? Component.literal(look) : Component.translatable("variant.ancientwarfarestructure." + look);
		return Component.translatable("item.ancientwarfarestructure.variant", super.getName(stack), name);
	}
}
