package net.mcreator.theobserver.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Only the path dropped on the mask screen is read. The derived pixels stay on this client. */
public final class MaskTexture {
    public static final Identifier ID=Identifier.fromNamespaceAndPath("the_observer","runtime/mask");
    static boolean available;
    public static boolean isAvailable(){return available;}
    private static int generation;
    private MaskTexture(){}
    static void clear(){
        generation++;
        if(available) Minecraft.getInstance().getTextureManager().release(ID);
        available=false;
    }
    static void importImage(Path path, java.util.function.Consumer<String> status){
        final int request=++generation;
        var mc=Minecraft.getInstance();
        CompletableFuture.supplyAsync(()->readFace(path)).whenComplete((face,error)->mc.execute(()->{
            if(request!=generation || mc.player==null) return;
            if(error!=null || face==null){status.accept("Image illisible. Le masque d’origine reste disponible.");return;}
            var texture=new DynamicTexture("Observer mask",64,64,true);
            var pixels=texture.getPixels();
            for(int y=0;y<64;y++) for(int x=0;x<64;x++)
                pixels.setPixel(x,y,face[y*64+x]);
            texture.upload();
            mc.getTextureManager().register(ID,texture);
            available=true;status.accept("Masque prêt. Scelle le fichier pour le voir.");
        }));
    }
    private static int[] readFace(Path path){
        try{
            if(!Files.isRegularFile(path)||Files.size(path)>8_000_000)return null;
            try(ImageInputStream stream=ImageIO.createImageInputStream(path.toFile())){
                if(stream==null)return null;
                var readers=ImageIO.getImageReaders(stream);
                if(!readers.hasNext())return null;
                var reader=readers.next();
                try{
                    String type=reader.getFormatName();
                    if(!type.equalsIgnoreCase("png")&&!type.equalsIgnoreCase("jpeg"))return null;
                    reader.setInput(stream);
                    int w=reader.getWidth(0),h=reader.getHeight(0);
                    if(w<1||h<1||(long)w*h>16_000_000)return null;
                    var param=reader.getDefaultReadParam();
                    int step=Math.max(1,Math.min(w,h)/64);
                    param.setSourceSubsampling(step,step,0,0);
                    BufferedImage image=reader.read(0,param);
                    int side=Math.min(image.getWidth(),image.getHeight());
                    int[] face;
                    try(var source=MaskTexture.class.getResourceAsStream("/assets/the_observer/textures/entities/observer_receiver.png")){
                        if(source==null)return null;
                        var atlas=ImageIO.read(new javax.imageio.stream.MemoryCacheImageInputStream(source));
                        face=atlas.getRGB(0,0,64,64,null,0,64);
                    }
                    for(int y=0;y<8;y++)for(int x=0;x<8;x++){
                        int rgb=image.getRGB((image.getWidth()-side)/2+x*side/8,(image.getHeight()-side)/2+y*side/8);
                        int light=((rgb>>>16&255)*3+(rgb>>>8&255)*6+(rgb&255))/10;
                        face[(y+8)*64+x+8]=0xff000000 | (light*3/4)<<16 | (light*2/3)<<8 | light/2;
                    }
                    return face;
                }finally{reader.dispose();}
            }
        }catch(IOException | RuntimeException ex){return null;}
    }
}
