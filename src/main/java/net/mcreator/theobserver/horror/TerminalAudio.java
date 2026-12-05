package net.mcreator.theobserver.horror;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.mcreator.theobserver.registry.TheObserverModSounds;

public final class TerminalAudio {
    private TerminalAudio() {}
    public static void ring(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, TheObserverModSounds.TERMINALSOUND.get(), SoundSource.BLOCKS, .9f, 1f);
    }
    public static void cue(ServerLevel level, BlockPos pos, HorrorSounds.Cue cue) {
        HorrorSounds.play(level,pos,cue);
    }
}
