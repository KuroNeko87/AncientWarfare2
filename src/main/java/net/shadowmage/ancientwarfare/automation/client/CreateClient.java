package net.shadowmage.ancientwarfare.automation.client;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.shadowmage.ancientwarfare.automation.compat.create.CouplingBlock;
import net.shadowmage.ancientwarfare.automation.compat.create.CreateCompat;

/** Nobody comes here without Create. */
final class CreateClient {
	private CreateClient() {}

	static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(CreateCompat.COUPLING_ENTITY.get(), context -> new TorqueRenderer.Coupling<>(context, be -> be.getBlockState().getValue(CouplingBlock.FACING)));
	}
}
