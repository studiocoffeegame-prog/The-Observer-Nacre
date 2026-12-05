package net.mcreator.theobserver.client;

import java.awt.image.BufferedImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid="the_observer",value=Dist.CLIENT)
public final class CinematicManager {
    private static Marker anchor;
    private static Entity previous;
    private static CameraType previousType;
    private static boolean hud, photograph, requested;
    private static Vec3 origin,entryOffset;
    private static int age, generation;
    private static float blend, field;
    static BufferedImage print;

    private static void mount(boolean photo){
        var mc=Minecraft.getInstance();
        previous=mc.getCameraEntity();
        previousType=mc.options.getCameraType();
        hud=mc.options.hideGui;
        Vec3 eye=mc.player.getEyePosition();
        var camera=mc.gameRenderer.getMainCamera();
        origin=camera.position().distanceToSqr(eye)<100?safePath(eye,camera.position()):eye;
        entryOffset=origin.subtract(eye);
        anchor=new Marker(EntityType.MARKER,mc.level);
        anchor.snapTo(origin,camera.isInitialized()?camera.yRot():mc.player.getYRot(),camera.isInitialized()?camera.xRot():mc.player.getXRot());
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(anchor);
        mc.options.hideGui=true;
        photograph=photo;
        requested=false;
        age=0;
        blend=0;
    }

    // Probe the four corners as well as the centre of the camera near plane.
    private static Vec3 safePath(Vec3 from,Vec3 to){
        var mc=Minecraft.getInstance();
        Vec3 delta=to.subtract(from);
        double extent=delta.length();
        if(extent<.001)return from;
        double travel=extent;
        for(int i=0;i<9;i++){
            Vec3 start=from.add((i%3-1)*.13,((i/3)%3-1)*.13,(i%3-1)*-.10);
            var hit=mc.level.clip(new ClipContext(start,start.add(delta),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player));
            if(hit.getType()!=HitResult.Type.MISS)travel=Math.min(travel,Math.max(0,hit.getLocation().distanceTo(start)-.18));
        }
        return from.add(delta.scale(travel/extent));
    }
    static void start(int id,int percent){start(id,percent,false);}
    static void start(int id,int percent,boolean photo){
        var mc=Minecraft.getInstance();
        if(percent<=0 || mc.level==null || mc.player==null || !mc.isWindowActive())return;
        mc.setScreen(new OpticsScreen(id,null,percent,photo));
    }
    private static float ease(float x){x=Math.clamp(x,0f,1f);return x*x*(3-2*x);}
    private static void aim(Vec3 eye,Vec3 target,float weight){
        Vec3 safe=safePath(anchor.position(),eye);
        Vec3 d=target.subtract(safe);
        var player=Minecraft.getInstance().player;
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
        anchor.setOldPosAndRot();
        anchor.setPos(safe);
        anchor.setYRot(Mth.approachDegrees(anchor.getYRot(),Mth.rotLerp(weight,player.getYRot(),yaw),photograph?180f:8f));
        anchor.setXRot(Mth.approachDegrees(anchor.getXRot(),Mth.lerp(weight,player.getXRot(),pitch),photograph?180f:5f));
    }
    static boolean boss(int id,int intensity,boolean photo){
        var mc=Minecraft.getInstance();
        var actor=mc.level==null?null:mc.level.getEntity(id);
        if(actor==null || mc.player==null || !mc.isWindowActive())return false;
        if(anchor==null)mount(photo);
        if(mc.getCameraEntity()!=anchor || mc.level!=anchor.level())return false;
        age++;
        field=photo?59:62-intensity*.15f;
        blend=photo?1:ease(age/22f)*ease((99-age)/21f);
        Vec3 eye=mc.player.getEyePosition(), target=actor.getEyePosition();
        Vec3 forward=target.subtract(eye).multiply(1,0,1).normalize();
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        double direction=SettingsScreen.framing()==OpenAIService.Framing.PROFIL?-1:1;
        double elevation=SettingsScreen.framing()==OpenAIService.Framing.PLONGEE?.85:.16;
        Vec3 desired=photo?eye.add(forward.scale(4.6)).add(side.scale(1.2)).add(0,.55,0)
                :eye.add(forward.scale(.5)).add(side.scale(direction*1.25*Math.sin(age*.018))).add(0,elevation,0);
        aim(safePath(eye,eye.add(entryOffset).lerp(desired,blend)),photo?eye.add(0,-.56,0):target.add(0,-.18,0),blend);
        if(photo && age==8 && anchor.position().distanceTo(eye)>2 && !requested){
            requested=true;
            int ticket=generation;
            var targetBuffer=mc.getMainRenderTarget();int scale=(targetBuffer.width%4==0 && targetBuffer.height%4==0)?4:1;
            Screenshot.takeScreenshot(targetBuffer,scale,image->{
                try(image){
                    if(ticket!=generation || mc.screen==null || !mc.isWindowActive())return;
                    var result=new BufferedImage(256,192,BufferedImage.TYPE_INT_RGB);
                    int w=image.getWidth(),h=image.getHeight();
                    int cropW=Math.min(w,Math.max(1,h*4/3)),cropH=Math.min(h,Math.max(1,w*3/4));
                    for(int y=0;y<192;y++)for(int x=0;x<256;x++)
                        result.setRGB(x,y,image.getPixel((w-cropW)/2+x*cropW/256,(h-cropH)/2+y*cropH/192));
                    print=result;
                    SettingsScreen.archive("Pièce jointe reçue. Archives / contrechamp.img");
                }
            });
        }
        return true;
    }
    static boolean mirror(BlockPos pos,Direction outward){
        var mc=Minecraft.getInstance();
        if(mc.player==null)return false;
        if(anchor==null)mount(false);
        Vec3 lens=Vec3.atCenterOf(pos).add(outward.getStepX()*-.235,0,outward.getStepZ()*-.235);
        blend=ease(++age/16f);field=51;
        Vec3 eye=lens.add(outward.getStepX()*1.35,.015,outward.getStepZ()*1.35);
        aim(safePath(origin,origin.lerp(eye,blend)),lens,blend);
        return true;
    }
    static boolean mounted(){return anchor!=null;}
    static void clear(){
        generation++;
        if(anchor==null)return;
        var mc=Minecraft.getInstance();
        if(mc.getCameraEntity()==anchor)mc.setCameraEntity(previous!=null && previous.level()==mc.level && !previous.isRemoved()?previous:mc.player);
        mc.options.setCameraType(previousType);mc.options.hideGui=hud;
        anchor=null;previous=null;previousType=null;photograph=false;
    }
    @SubscribeEvent public static void player(RenderPlayerEvent.Pre<?> event){
        var p=Minecraft.getInstance().player;
        if(anchor!=null && !photograph && p!=null && event.getRenderState().id==p.getId())event.setCanceled(true);
    }
    @SubscribeEvent public static void field(ViewportEvent.ComputeFov e){
        if(anchor!=null && e.usedConfiguredFov())e.setFOV(e.getFOV()+(field-e.getFOV())*blend);
    }
}
