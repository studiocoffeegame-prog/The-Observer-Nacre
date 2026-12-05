package net.mcreator.theobserver.registry;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import net.mcreator.theobserver.client.renderer.ObserverRenderer;

@EventBusSubscriber(Dist.CLIENT)
public class TheObserverModEntityRenderers {
    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(net.mcreator.theobserver.client.renderer.ReceiverModel.LAYER,
                net.mcreator.theobserver.client.renderer.ReceiverModel::layer);
    }
    @SubscribeEvent
	public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(net.mcreator.theobserver.mirror.SilverMirrorEntity.TYPE.get(),
                net.mcreator.theobserver.client.renderer.SilverMirrorRenderer::new);
        event.registerEntityRenderer(TheObserverModEntities.OBSERVER.get(), ObserverRenderer::new);
	}
}