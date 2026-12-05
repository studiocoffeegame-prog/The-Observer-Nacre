package net.mcreator.theobserver.horror;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.mcreator.theobserver.registry.TheObserverModParticleTypes;

/** The particle registered by MCreator, not the vanilla note particle. */
public final class TerminalEffects {
    private TerminalEffects() {}
    public static void ring(ServerLevel level, BlockPos pos) {
        level.sendParticles(TheObserverModParticleTypes.SOUND_PARTICLE.get(),
            pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5,
            5, .18, .12, .18, .012);
    }
}
