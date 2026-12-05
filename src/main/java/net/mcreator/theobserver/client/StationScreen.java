package net.mcreator.theobserver.client;

import java.awt.Rectangle;
import java.awt.image.DataBufferInt;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.mcreator.theobserver.station.StationDesk;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryUtil;

/** The game displays a single texture; AWT only rasterizes into offscreen memory. */
final class StationScreen extends Screen implements StationDesk.Host {
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("the_observer","runtime/workstation");
    private final String initial;
    private StationDesk desk;
    private DynamicTexture texture;
    private int[] abgr;
    private int x0,y0,drawW,drawH,lastX,lastY,lastRevision=-1,mirrorRevision=-1;
    private long lastTime,lastClock=-1;
    private boolean wasFocused=true;
    StationScreen(String initial){super(Component.literal("Nacre · Poste de veille"));this.initial=initial;}

    @Override protected void init(){
        int h=560,w=Math.clamp((int)Math.round(h*(double)width/Math.max(1,height)),760,1280);
        if(desk==null){desk=new StationDesk(w,h,initial,this);loadTypeface();}
        w=desk.width;h=desk.height;
        double k=Math.min(width/(double)w,height/(double)h);
        drawW=Math.max(1,(int)(w*k));drawH=Math.max(1,(int)(h*k));x0=(width-drawW)/2;y0=(height-drawH)/2;
        if(texture==null){
            texture=new DynamicTexture("Nacre desktop",w,h,true);
            Minecraft.getInstance().getTextureManager().register(TEXTURE,texture);
            abgr=new int[w*h];
        }
        desk.dirty();
    }
    private static net.mcreator.theobserver.station.StationTypeface cachedFace;
    private static Object lastResources;
    private static java.util.concurrent.CompletableFuture<net.mcreator.theobserver.station.StationTypeface> loadingFace;
    private void loadTypeface(){
        var manager=Minecraft.getInstance().getResourceManager();
        if(lastResources==manager && cachedFace!=null){desk.setTypeface(cachedFace);return;}
        if(lastResources!=manager || loadingFace==null){
            lastResources=manager;cachedFace=null;
            loadingFace=java.util.concurrent.CompletableFuture.supplyAsync(()->{
            var face=new net.mcreator.theobserver.station.StationTypeface();
            try(var reader=manager.openAsReader(Identifier.parse("minecraft:font/include/default.json"))){
                var providers=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("providers");
                for(var element:providers){
                    var entry=element.getAsJsonObject();
                    if(!entry.has("file") || !entry.has("chars"))continue;
                    var file=Identifier.parse(entry.get("file").getAsString());
                    if(!java.util.Set.of("font/ascii.png","font/accented.png","font/nonlatin_european.png").contains(file.getPath()))continue;
                    try(var in=manager.open(Identifier.fromNamespaceAndPath(file.getNamespace(),"textures/"+file.getPath()))){
                        var image=javax.imageio.ImageIO.read(in);
                        var rows=new java.util.ArrayList<String>();
                        entry.getAsJsonArray("chars").forEach(row->rows.add(row.getAsString()));
                        face.add(image,rows,entry.has("height")?entry.get("height").getAsInt():8,entry.get("ascent").getAsInt());
                    }
                }
                return face;
            }catch(java.io.IOException|RuntimeException ex){return null;}
            });
        }
        loadingFace.thenAccept(face->Minecraft.getInstance().execute(()->{
            if(lastResources!=manager || face==null)return;
            cachedFace=face;if(Minecraft.getInstance().screen==this)desk.setTypeface(face);
        }));
    }
    void open(String app){desk.open(app);}
    String active(){return desk==null?initial:desk.active();}
    void message(String msg){desk.message(msg);}
    void log(String msg){desk.appendLog(msg);}
    void input(String app,String value){desk.setInput(app,value);}
    private int sx(double x){return (int)Math.floor((x-x0)*desk.width/drawW);}
    private int sy(double y){return (int)Math.floor((y-y0)*desk.height/drawH);}
    private void refresh(int x,int y,boolean force){
        long now=System.nanoTime(),clock=now/1_000_000_000L;
        boolean changed=desk.revision()!=lastRevision || mirrorRevision!=MirrorFeed.revision() || lastClock!=clock
                || x!=lastX || y!=lastY || active().equals("glitch");
        if(!force && (!changed || now-lastTime<33_000_000L))return;
        var rendered=desk.render(x,y);
        int[] rgb=((DataBufferInt)rendered.getRaster().getDataBuffer()).getData();
        for(int i=0;i<rgb.length;i++){int c=rgb[i];abgr[i]=(c&0xff00ff00)|(c>>>16&255)|(c&255)<<16;}
        var pixels=texture.getPixels();
        if(pixels!=null){
            MemoryUtil.memIntBuffer(pixels.getPointer(),abgr.length).put(abgr);
            texture.upload();
        }
        lastRevision=desk.revision();mirrorRevision=MirrorFeed.revision();
        lastX=x;lastY=y;lastTime=now;lastClock=clock;
    }
    @Override public void extractBackground(GuiGraphicsExtractor graphics,int mx,int my,float partial){
        graphics.fill(0,0,width,height,0xff101f20);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial){
        refresh(sx(mx),sy(my),false);
        g.fill(0,0,width,height,0xff101f20);
        g.blit(TEXTURE,x0,y0,x0+drawW,y0+drawH,0,1,0,1);
        Rectangle rect=desk.portrait();
        var p=Minecraft.getInstance().player;
        if(rect!=null && p!=null && MirrorFeed.image()==null){
            var skin=p.getSkin().body().texturePath();
            int cx=x0+(rect.x+rect.width/2)*drawW/desk.width;
            int top=y0+(rect.y+rect.height/9)*drawH/desk.height;
            int h=Math.max(4,rect.height*drawH/desk.height/3);
            g.blit(skin,cx-h/2,top,cx+h/2,top+h,16/64f,8/64f,8/64f,16/64f);
            g.blit(skin,cx-h/2,top,cx+h/2,top+h,48/64f,40/64f,8/64f,16/64f);
            g.blit(skin,cx-h/2,top+h,cx+h/2,top+5*h/2,28/64f,20/64f,20/64f,32/64f);
            g.blit(skin,cx-h,top+h,cx-h/2,top+5*h/2,48/64f,44/64f,20/64f,32/64f);
            g.blit(skin,cx+h/2,top+h,cx+h,top+5*h/2,40/64f,36/64f,52/64f,64/64f);
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice){
        if(event.button()!=GLFW.GLFW_MOUSE_BUTTON_LEFT)return false;
        int x=sx(event.x()),y=sy(event.y());refresh(x,y,true);desk.click(x,y);return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){desk.drag(sx(event.x()),sy(event.y()));return true;}
    @Override public boolean mouseReleased(MouseButtonEvent event){desk.release();return true;}
    @Override public boolean keyPressed(KeyEvent e){
        switch(e.key()){
            case GLFW.GLFW_KEY_ESCAPE -> desk.escape();
            case GLFW.GLFW_KEY_TAB -> desk.tab((e.modifiers()&GLFW.GLFW_MOD_SHIFT)!=0);
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER -> desk.enter();
            case GLFW.GLFW_KEY_BACKSPACE -> desk.backspace();
            case GLFW.GLFW_KEY_V -> {
                if(!desk.typing() || (e.modifiers()&(GLFW.GLFW_MOD_CONTROL|GLFW.GLFW_MOD_SUPER))==0)return false;
                desk.type(Minecraft.getInstance().keyboardHandler.getClipboard());
            }
            default -> {return super.keyPressed(e);}
        }
        return true;
    }
    @Override public boolean charTyped(CharacterEvent e){if(!desk.typing())return false;desk.type(Character.toString(e.codepoint()));return true;}
    @Override public void tick(){
        desk.tick();
        boolean focused=Minecraft.getInstance().isWindowActive();
        if(wasFocused && !focused)SettingsScreen.suspendMedia();
        wasFocused=focused;
    }
    @Override public void removed(){
        SettingsScreen.suspendMedia();
        if(texture!=null){Minecraft.getInstance().getTextureManager().release(TEXTURE);texture=null;}
        super.removed();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public String value(String k){return SettingsScreen.value(k);}
    @Override public List<String> mail(){return SettingsScreen.letters();}
    @Override public java.awt.image.BufferedImage photograph(){return CinematicManager.print;}
    @Override public java.awt.image.BufferedImage mirrorImage(){return MirrorFeed.image();}
    @Override public void action(String action,String text){SettingsScreen.act(this,action,text);}
}
