package net.shadowmage.ancientwarfare.core.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.api.Glance;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.structure.conquest.Protection;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.function.Consumer;

/** Only Jade ever loads this package, so the mod runs without it. The words come from the server, see {@link Glance}. */
@WailaPlugin
public class AWJadePlugin implements IWailaPlugin {
	@Override
	public void register(IWailaCommonRegistration registration) {
		registration.registerBlockDataProvider(Blocks.INSTANCE, BlockEntity.class);
		registration.registerEntityDataProvider(People.INSTANCE, Npc.class);
	}

	@Override
	public void registerClient(IWailaClientRegistration registration) {
		registration.registerBlockComponent(Blocks.INSTANCE, Block.class);
		registration.registerEntityComponent(People.INSTANCE, Npc.class);
	}

	private abstract static class Words<T extends Accessor<?>> implements IServerDataProvider<T>, IComponentProvider<T> {
		private final ResourceLocation id;

		Words(String id) {
			this.id = AncientWarfareCore.id(id);
		}

		abstract void say(T at, Consumer<Component> say);

		@Override
		public ResourceLocation getUid() {
			return id;
		}

		@Override
		public void appendServerData(CompoundTag tag, T at) {
			ListTag lines = new ListTag();
			say(at, c -> {
				CompoundTag line = new CompoundTag(); // a list takes one kind of tag, and plain words are another kind than words with values
				line.put("t", ComponentSerialization.CODEC.encodeStart(at.nbtOps(), c).getOrThrow());
				lines.add(line);
			});
			if (!lines.isEmpty()) {
				tag.put(id.toString(), lines);
			}
		}

		@Override
		public void appendTooltip(ITooltip tooltip, T at, IPluginConfig config) {
			for (Tag line : at.getServerData().getList(id.toString(), Tag.TAG_COMPOUND)) {
				ComponentSerialization.CODEC.parse(at.nbtOps(), ((CompoundTag) line).get("t")).result().ifPresent(tooltip::add);
			}
		}
	}

	private static final class Blocks extends Words<BlockAccessor> {
		static final Blocks INSTANCE = new Blocks();

		private Blocks() {
			super("blocks");
		}

		@Override
		public boolean shouldRequestData(BlockAccessor at) {
			return at.getBlockEntity() instanceof Glance || at.getBlockEntity() instanceof Container;
		}

		@Override
		void say(BlockAccessor at, Consumer<Component> say) {
			if (at.getBlockEntity() instanceof Glance glance) {
				glance.glance(at.getPlayer(), say);
			}
			if (at.getLevel() instanceof ServerLevel level && at.getBlockEntity() != null) {
				Protection.glance(level, at.getPosition(), at.getPlayer(), say);
			}
		}
	}

	private static final class People extends Words<EntityAccessor> {
		static final People INSTANCE = new People();

		private People() {
			super("people");
		}

		@Override
		void say(EntityAccessor at, Consumer<Component> say) {
			if (at.getEntity() instanceof Glance glance) {
				glance.glance(at.getPlayer(), say);
			}
		}
	}
}
