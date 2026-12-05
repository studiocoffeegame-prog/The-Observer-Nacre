package net.mcreator.theobserver.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.mcreator.theobserver.mirror.SilverMirrorBlock;
import net.mcreator.theobserver.registry.TheObserverModBlocks;

/** Transparent viewfinder. Escape, focus loss and F8 release both cameras. */
final class OpticsScreen extends Screen {
    private final int entity, intensity;
    private final BlockPos mirror;
    private final boolean photograph;
    private int ticks;
    private final long opened=System.nanoTime();
    private Button activate,exit;
    OpticsScreen(int entity,BlockPos mirror,int intensity){
        this(entity,mirror,intensity,false);
    }
    OpticsScreen(int entity,BlockPos mirror,int intensity,boolean photograph){
        super(Component.literal(mirror==null?"Veille · plan fixe":"Miroir de veille"));
        this.photograph=photograph;this.entity=entity;this.mirror=mirror;this.intensity=intensity;
    }
    @Override protected void init(){
        exit=addWidget(Button.builder(Component.literal("Quitter"),b->onClose()).bounds(width-65,height-27,57,20).build());
        if(mirror!=null){
            activate=addWidget(Button.builder(Component.literal("Activer ou couper la webcam locale pour trente secondes"),b->{
                if(MirrorFeed.running())MirrorFeed.stop();
                else SettingsScreen.startMirror(this,mirror);
            }).bounds(7,height-27,Math.min(width-84,188),20).build());
        }
    }
    @Override public void tick(){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||!mc.player.isAlive()||mc.player.hurtTime>0||mc.player.isOnFire()||mc.player.getAirSupply()<160||!mc.isWindowActive()){onClose();return;}
        long elapsed=System.nanoTime()-opened;
        if(mirror!=null){
            var state=mc.level.getBlockState(mirror);
            if(!state.is(TheObserverModBlocks.SILVER_MIRROR.get()) ||
                    mc.player.distanceToSqr(mirror.getX()+.5,mirror.getY()+.5,mirror.getZ()+.5)>36){onClose();return;}
            CinematicManager.mirror(mirror,state.getValue(SilverMirrorBlock.FACING));
        }else{
            if(++ticks>=(photograph?15:100) || elapsed>=7_000_000_000L){onClose();return;}
            if(!CinematicManager.boss(entity,intensity,photograph) && elapsed>1_000_000_000L)onClose();
        }
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float t){}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        if(photograph)return;
        g.fill(0,0,width,19,0xef102224);g.fill(0,height-48,width,height,0xef102224);
        g.text(font,mirror==null?"NACRE   /   Prise de vue fixe":"NACRE   /   Miroir de veille",8,6,0xffdde9d7,false);
        if(mirror!=null){
            String status=MirrorFeed.status()+(MirrorFeed.running()?"  ·  "+MirrorFeed.remaining()+" s":"");
            g.text(font,font.plainSubstrByWidth(status,width-16),8,height-41,0xffb9cfbe,false);
            draw(g,activate,MirrorFeed.running()?"Couper la webcam":"Ma webcam ici · 30 s",mx,my,true);
        }else g.text(font,"Échap pour quitter le plan",8,height-19,0xffc2d2bc,false);
        draw(g,exit,"Quitter",mx,my,false);
    }
    private void draw(GuiGraphicsExtractor g,Button b,String label,int mx,int my,boolean accent){
        int x=b.getX(),y=b.getY(),w=b.getWidth(),h=b.getHeight();
        boolean hover=b.isMouseOver(mx,my)||b.isFocused();
        g.fill(x,y,x+w,y+h,accent?(hover?0xfff0ac78:0xffda945e):(hover?0xff54706a:0xff384e49));
        g.centeredText(font,label,x+w/2,y+(h-8)/2,accent?0xff182727:0xffe9f2e4);
    }
    @Override public void removed(){MirrorFeed.stop();CinematicManager.clear();super.removed();}
    @Override public boolean isPauseScreen(){return false;}
}
