package net.mcreator.theobserver.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.mcreator.theobserver.client.MirrorFeed;
import net.mcreator.theobserver.mirror.*;

public final class SilverMirrorRenderer implements BlockEntityRenderer<SilverMirrorEntity,SilverMirrorRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        Identifier texture; Direction facing;
        boolean live, back, crouch;
        float offsetX, offsetY, scale, gait;
    }
    public SilverMirrorRenderer(BlockEntityRendererProvider.Context context){}
    @Override public State createRenderState(){return new State();}

    @Override public void extractRenderState(SilverMirrorEntity be,State s,float partial,Vec3 cam,ModelFeatureRenderer.CrumblingOverlay overlay){
        BlockEntityRenderer.super.extractRenderState(be,s,partial,cam,overlay);
        s.texture=null;
        var p=Minecraft.getInstance().player;
        if(p==null)return;
        s.facing=be.getBlockState().getValue(SilverMirrorBlock.FACING);
        var pos=be.getBlockPos();
        var center=Vec3.atCenterOf(pos);
        var toCam=cam.subtract(center);
        if(toCam.x*s.facing.getStepX()+toCam.z*s.facing.getStepZ()<-.20 || toCam.lengthSqr()>64)return;
        s.live=MirrorFeed.visibleAt(pos);
        s.texture=s.live?MirrorFeed.ID:p.getSkin().body().texturePath();
        var delta=p.position().subtract(center);
        float depth=(float)(delta.x*s.facing.getStepX()+delta.z*s.facing.getStepZ());
        if(!s.live && depth<-.1f){s.texture=null;return;}
        s.scale=Math.clamp(1.12f/(.65f+Math.max(.2f,depth)),.28f,1.10f);
        s.offsetX=(float)Math.clamp((delta.x*s.facing.getStepZ()-delta.z*s.facing.getStepX())*.24,-.25,.25);
        s.offsetY=(float)Math.clamp((p.getEyePosition().y-center.y)*.20,-.14,.12);
        var look=p.getLookAngle();
        s.back=look.x*s.facing.getStepX()+look.z*s.facing.getStepZ()>.45;
        s.crouch=p.isShiftKeyDown();
        s.gait=(float)Math.sin((p.tickCount+partial)*.55)*Math.min(1f,(float)p.getDeltaMovement().horizontalDistance()*9f);
    }
    @Override public void submit(State s,PoseStack matrices,SubmitNodeCollector nodes,CameraRenderState cameraState){
        if(s.texture==null)return;
        matrices.pushPose();
        matrices.translate(.5,0,.5);
        matrices.mulPose(Axis.YP.rotationDegrees(180-s.facing.toYRot()));
        nodes.submitCustomGeometry(matrices,RenderTypes.entityCutout(s.texture),(pose,b)->{
            if(s.live){
                // Centre-crop the 4:3 feed to the physical aperture.
                quad(pose,b,-.433f,.105f,.433f,.932f,.107f,0,.893f,1,0xffffffff,0xf000f0);
            }else{
                float k=s.scale;
                float x=s.offsetX,y=.52f+s.offsetY-(s.crouch?.06f:0);
                float h=.25f*k,w=.22f*k,arm=.075f*k;
                int col=0xffb7d1c9,light=Math.max(s.lightCoords,0x900090);
                float hx=s.back?24:8,tx=s.back?32:20;
                portrait(pose,b,x-w/2,y,x+w/2,y+h,hx,8,8,8,col,light);
                portrait(pose,b,x-w/2,y,x+w/2,y+h,s.back?56:40,8,8,8,0xffc4d4d1,light);
                portrait(pose,b,x-w/2,y-h*1.5f,x+w/2,y,tx,20,8,12,col,light);
                float sway=s.gait*.045f*k;
                portrait(pose,b,x-w/2-arm,y-h*1.5f+sway,x-w/2,y+sway,44,20,4,12,col,light);
                portrait(pose,b,x+w/2,y-h*1.5f-sway,x+w/2+arm,y-sway,36,52,4,12,col,light);
                portrait(pose,b,x-w/2,y-h*3,x,y-h*1.5f,4,20,4,12,col,light);
                portrait(pose,b,x,y-h*3,x+w/2,y-h*1.5f,20,52,4,12,col,light);
            }
        });
        matrices.popPose();
    }
    private static void portrait(PoseStack.Pose p,VertexConsumer b,float x0,float y0,float x1,float y1,
                                 float u,float v,float w,float h,int tint,int light){
        float l=Math.max(x0,-.433f),r=Math.min(x1,.433f),bot=Math.max(y0,.105f),top=Math.min(y1,.932f);
        if(l>=r || bot>=top)return;
        float ul=(u+w*(1-(l-x0)/(x1-x0)))/64,ur=(u+w*(1-(r-x0)/(x1-x0)))/64;
        float vt=(v+h*(y1-top)/(y1-y0))/64,vb=(v+h*(y1-bot)/(y1-y0))/64;
        quad(p,b,l,bot,r,top,ul,vt,ur,vb,tint,light);
    }
    private static void quad(PoseStack.Pose p,VertexConsumer b,float left,float bottom,float right,float top,
                             float u0,float v0,float u1,float v1,int color,int light){
        vertex(p,b,-left,top,u0,v0,color,light);vertex(p,b,-left,bottom,u0,v1,color,light);
        vertex(p,b,-right,bottom,u1,v1,color,light);vertex(p,b,-right,top,u1,v0,color,light);
    }
    private static void vertex(PoseStack.Pose p,VertexConsumer b,float x,float y,float u,float v,int color,int light){
        b.addVertex(p,x,y,.234f).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(p,0,0,-1);
    }
}
