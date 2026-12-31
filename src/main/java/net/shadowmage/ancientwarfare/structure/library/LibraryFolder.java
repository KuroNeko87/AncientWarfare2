package net.shadowmage.ancientwarfare.structure.library;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.validation.DirectoryValidator;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

/** config/ancientwarfare/structure_packs: datapacks, as folders or zips, that are there in every world. For modpacks; in 1.12.2 the place was config/ancientwarfare/structures/included. */
public final class LibraryFolder {
	public static final Path PATH = FMLPaths.CONFIGDIR.get().resolve("ancientwarfare").resolve("structure_packs");

	private LibraryFolder() {}

	public static void find(AddPackFindersEvent event) {
		if (event.getPackType() != PackType.SERVER_DATA) {
			return;
		}
		event.addRepositorySource(accept -> {
			try {
				Files.createDirectories(PATH);
				FolderRepositorySource.discoverPacks(PATH, new DirectoryValidator(p -> false), (path, supplier) -> {
					String name = path.getFileName().toString();
					Pack pack = Pack.readMetaAndCreate(new PackLocationInfo("ancientwarfare/" + name, Component.literal(name), PackSource.DEFAULT, Optional.empty()), supplier, PackType.SERVER_DATA,
							new PackSelectionConfig(true, Pack.Position.TOP, false));
					if (pack != null) {
						accept.accept(pack);
					}
				});
			}
			catch (IOException e) {
				AncientWarfareCore.LOG.error("The packs in {} cannot be read", PATH.getFileName(), e);
			}
		});
	}
}
