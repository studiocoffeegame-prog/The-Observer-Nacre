package net.mcreator.theobserver.registry;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;

import net.mcreator.theobserver.TheObserverMod;

public class TheObserverModSounds {
	public static final DeferredRegister<SoundEvent> REGISTRY = DeferredRegister.create(Registries.SOUND_EVENT, TheObserverMod.MODID);
	public static final DeferredHolder<SoundEvent, SoundEvent> TERMINALSOUND = REGISTRY.register("terminalsound", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("the_observer", "terminalsound")));
	static {
        REGISTRY.register("relay_voice",()->SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(TheObserverMod.MODID,"relay_voice")));
        for (var cue : net.mcreator.theobserver.horror.HorrorSounds.Cue.values()) {
            String path = "horror_" + cue.name().toLowerCase(java.util.Locale.ROOT);
            REGISTRY.register(path, () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(TheObserverMod.MODID, path)));
        }
    }
}
