package net.mcreator.theobserver.horror;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.mcreator.theobserver.entity.ObserverEntity;
import net.mcreator.theobserver.registry.TheObserverModEntities;

/** Brief stationary apparition, disappears when the player looks toward it. */
public final class ObserverApparition {
    private ObserverApparition() {}
    public static UUID show(ServerLevel level,ServerPlayer player) {
        return place(level,player,false);
    }
    static UUID distant(ServerLevel level,ServerPlayer player){return place(level,player,true);}
    private static UUID place(ServerLevel level,ServerPlayer player,boolean far) {
        Vec3 look=player.getLookAngle();
        Vec3 horizontal=new Vec3(look.x,0,look.z);
        if(horizontal.lengthSqr()<.01)horizontal=new Vec3(0,0,1);
        horizontal=horizontal.normalize();
        Vec3 side=new Vec3(-horizontal.z,0,horizontal.x);
        int sign=level.getRandom().nextBoolean()?1:-1;
        for(int dist:far?new int[]{21,17,14}:new int[]{8,10,6,12})for(int offset:new int[]{5*sign,-5*sign,2*sign,-2*sign,0}) {
            BlockPos origin=BlockPos.containing(player.position().add(horizontal.scale(dist)).add(side.scale(offset)));
            for(int dy=-2;dy<=2;dy++) {
                BlockPos feet=origin.above(dy);
                if(!level.hasChunkAt(feet)||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP)
                    ||!level.getBlockState(feet).isAir()||!level.getBlockState(feet.above()).isAir())continue;
                ObserverEntity ghost=TheObserverModEntities.OBSERVER.get().create(level,EntitySpawnReason.EVENT);
                if(ghost==null)return null;
                ghost.setPos(feet.getX()+.5,feet.getY(),feet.getZ()+.5);
                if(!level.noCollision(ghost))continue;
                ghost.markTemporary();ghost.playClip("apparition");
                ghost.setNoAi(!far);
                ghost.setSilent(true);
                ghost.setInvulnerable(true);
                ghost.setYRot(player.getYRot()+180);
                if (!level.addFreshEntity(ghost)) return null;
                if(far){
                    for(int n=0;n<10;n++){
                        BlockPos cover=feet.offset(level.getRandom().nextInt(9)-4,0,level.getRandom().nextInt(9)-4);
                        if(!level.hasChunkAt(cover) || !level.getBlockState(cover).isAir() || !level.getBlockState(cover.below()).isSolid())continue;
                        boolean wall=false;
                        for(var face:net.minecraft.core.Direction.Plane.HORIZONTAL)
                            if(level.getBlockState(cover.relative(face).above()).isSolid()){wall=true;break;}
                        if(wall && ghost.getNavigation().moveTo(cover.getX()+.5,cover.getY(),cover.getZ()+.5,1.25))break;
                    }
                }
                if(!far)HorrorAtmosphere.reveal(level,feet);
                return ghost.getUUID();
            }
        }
        return null;
    }
    public static UUID replay(ServerLevel level,Vec3 position){
        if(!level.hasChunkAt(BlockPos.containing(position)))return null;
        var actor=TheObserverModEntities.OBSERVER.get().create(level,EntitySpawnReason.EVENT);
        if(actor==null)return null;
        actor.setPos(position.x,position.y,position.z);
        actor.markTemporary();actor.setNoAi(true);actor.setNoGravity(true);actor.setSilent(true);actor.setInvulnerable(true);
        return level.addFreshEntity(actor)?actor.getUUID():null;
    }
    public static boolean observed(ServerLevel level,ServerPlayer player,UUID id) {
        if(id==null)return false;
        var ghost=level.getEntity(id);
        if(ghost==null)return false;
        Vec3 toward=ghost.getEyePosition().subtract(player.getEyePosition());
        if(toward.lengthSqr()>48*48)return false;
        if(toward.lengthSqr()<.01)return true;
        return player.hasLineOfSight(ghost) && player.getLookAngle().dot(toward.normalize())>.965;
    }
    public static void clear(ServerLevel level,UUID id) {
        if(id==null)return;
        var ghost=level.getEntity(id);
        if(ghost!=null)ghost.discard();
    }
}
