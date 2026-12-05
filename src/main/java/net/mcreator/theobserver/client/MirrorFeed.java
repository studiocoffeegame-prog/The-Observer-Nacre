package net.mcreator.theobserver.client;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.mcreator.theobserver.station.MirrorCamera;
import net.mcreator.theobserver.station.MirrorStream;

/** Render-thread ownership. A physical mirror and the terminal cannot share a feed. */
public final class MirrorFeed {
    public static final Identifier ID=Identifier.fromNamespaceAndPath("the_observer","runtime/local_mirror");
    private static Screen owner;
    private static BlockPos glass;
    private static MirrorCamera camera;
    private static DynamicTexture texture;
    private static BufferedImage image;
    private static String status="Webcam coupée";
    private static int revision;
    private MirrorFeed(){}
    static void begin(Screen screen,BlockPos pos,int device,boolean openCv){
        stop();
        var mc=Minecraft.getInstance();
        if(mc.screen!=screen || mc.player==null || !mc.isWindowActive())return;
        owner=screen;glass=pos;
        camera=new MirrorCamera(device,openCv);
        status=camera.status();revision++;
    }
    static void tick(){
        if(camera==null)return;
        var mc=Minecraft.getInstance();
        if(mc.screen!=owner || mc.player==null || mc.level==null || !mc.isWindowActive()
                || glass!=null && (mc.player.distanceToSqr(glass.getX()+.5,glass.getY()+.5,glass.getZ()+.5)>36
                || !mc.level.getBlockState(glass).is(net.mcreator.theobserver.registry.TheObserverModBlocks.SILVER_MIRROR.get()))){
            stop();return;
        }
        if(camera.closed()){String end=camera.status();stop();status=end;return;}
        status=camera.status();
        int[] frame=camera.pollFrame();
        if(frame==null)return;
        int w=MirrorStream.WIDTH,h=MirrorStream.HEIGHT;
        if(glass==null){
            if(image==null)image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        System.arraycopy(frame,0,((DataBufferInt)image.getRaster().getDataBuffer()).getData(),0,frame.length);
        }else{
            if(texture==null){
                texture=new DynamicTexture("Observer optical mirror",w,h,true);
                mc.getTextureManager().register(ID,texture);
            }
            var pixels=texture.getPixels();
            if(pixels!=null){
                for(int y=0;y<h;y++)for(int x=0;x<w;x++)pixels.setPixel(x,y,frame[y*w+x]);
                texture.upload();
            }
        }
        revision++;
    }
    public static boolean visibleAt(BlockPos pos){return camera!=null && !camera.closed() && texture!=null && pos.equals(glass);}
    static boolean running(){return camera!=null && !camera.closed();}
    static String status(){return status;}
    static int remaining(){return camera==null?0:camera.secondsLeft();}
    static BufferedImage image(){return image;}
    static int revision(){return revision;}
    static void stop(){
        if(camera!=null)camera.close();
        camera=null;owner=null;glass=null;image=null;
        if(texture!=null){Minecraft.getInstance().getTextureManager().release(ID);texture=null;}
        status="Webcam coupée";revision++;
    }
}
