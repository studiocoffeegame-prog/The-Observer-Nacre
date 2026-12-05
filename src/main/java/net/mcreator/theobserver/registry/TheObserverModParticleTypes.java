package net.mcreator.theobserver.registry;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleType;

import net.mcreator.theobserver.TheObserverMod;

public class TheObserverModParticleTypes {
	public static final DeferredRegister<ParticleType<?>> REGISTRY = DeferredRegister.create(Registries.PARTICLE_TYPE, TheObserverMod.MODID);
	public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUND_PARTICLE = REGISTRY.register("sound_particle", () -> new SimpleParticleType(true));
}