package net.mcreator.theobserver.client;

import net.minecraft.client.Minecraft;
import net.mcreator.theobserver.entity.ObserverEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid="the_observer",value=Dist.CLIENT)
public final class SignalAtmosphere {
    static int actor=-1;
    private static float signal;
    static void reset(){actor=-1;signal=0;}
    static void tick(int intensity){
        var mc=Minecraft.getInstance();
        float target=0;
        if(actor>=0 && mc.level!=null && mc.player!=null && mc.level.getEntity(actor) instanceof ObserverEntity a)
            target=Math.clamp(1-mc.player.distanceTo(a)/32f,0f,1f)*intensity*.01f;
        signal+=(target-signal)*.11f;
        if(intensity==0 || signal<.002f)signal=0;
    }
    @SubscribeEvent public static void haze(ViewportEvent.ComputeFogColor e){
        if(signal==0)return;
        e.setRed(e.getRed()*(1-.20f*signal));e.setGreen(e.getGreen()*(1-.09f*signal));
    }
    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov e){
        var mc=Minecraft.getInstance();
        if(signal>0 && !CinematicManager.mounted() && mc.player!=null && e.usedConfiguredFov())
            e.setFOV(e.getFOV()-signal*(.6f+.25f*(float)Math.sin(mc.player.tickCount*.043)));
    }
    @SubscribeEvent public static void tilt(ViewportEvent.ComputeCameraAngles e){
        var player=Minecraft.getInstance().player;
        if(player!=null && signal>0 && CinematicManager.mounted())
            e.setRoll(e.getRoll()+signal*.15f*(float)Math.sin(player.tickCount*.13));
    }
    @SubscribeEvent public static void overlay(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        if(signal<=0 || mc.player==null || mc.screen!=null || mc.options.hideGui)return;
        var g=e.getGuiGraphics();int w=g.guiWidth(),h=g.guiHeight(),edge=Math.max(2,h/7);
        int tint=((int)(48*signal)<<24)|0x102028;
        g.fillGradient(0,0,w,edge,tint,0);g.fillGradient(0,h-edge,w,h,0,tint);
        for(int i=0;i<8;i++){
            int a=(int)((8-i)*3*signal)<<24;
            g.fill(w*i/120,0,w*(i+1)/120,h,a);g.fill(w-w*(i+1)/120,0,w-w*i/120,h,a);
        }
        int y=(mc.player.tickCount/2)%Math.max(1,h);
        g.fill(w/6,y,w*2/3,y+1,((int)(13*signal)<<24)|0x99beb3);
    }
}
