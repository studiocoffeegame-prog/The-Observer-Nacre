package net.mcreator.theobserver.horror;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;

/** Light, server-authoritative atmospheric effects. Called only while a terminal is ticking. */
public final class HorrorAtmosphere {
    private HorrorAtmosphere() {}
    public static void tick(ServerLevel level, BlockPos pos) {
        if (!ScenarioManager.activeAt(level,pos)) return;
        long time=level.getGameTime();
        if(time%100==0) level.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+.7,pos.getZ()+.5,2,.15,.08,.15,.003);
        if(time%260==0) HorrorSounds.play(level,pos,HorrorSounds.Cue.STATIC_LOW);
    }
    public static void reveal(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+1.2,pos.getZ()+.5,24,.45,.65,.45,.015);
        level.sendParticles(ParticleTypes.PORTAL,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,18,.4,.8,.4,.08);
    }
    public static void shock(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+1.3,pos.getZ()+.5,1,0,0,0,0);
        level.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,45,.6,.9,.6,.07);
    }
}
