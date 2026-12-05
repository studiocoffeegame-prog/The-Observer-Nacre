package net.mcreator.theobserver.registry;

import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import net.mcreator.theobserver.client.particle.SoundParticleParticle;

@EventBusSubscriber(Dist.CLIENT)
public class TheObserverModParticles {
	@SubscribeEvent
	public static void registerParticles(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(TheObserverModParticleTypes.SOUND_PARTICLE.get(), SoundParticleParticle::provider);
	}
}