package net.mcreator.theobserver.client;

import java.nio.*;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class RelayMedia {
    private static final Identifier[] ids=new Identifier[3];
    static final Identifier VOICE=Identifier.parse("the_observer:relay_voice");
    private record Fade(DynamicTexture texture,int[] from,int[] to,int step){}
    private static final Fade[] fades=new Fade[3];
    private static final int[][] current=new int[3][];
    private static long speakingUntil;
    private static int speakerId;
    public static boolean speaking(int id){return id==speakerId && System.nanoTime()<speakingUntil;}
    public static Identifier texture(int form){return ids[form];}
    static void release(){
        var mc=Minecraft.getInstance();
        for(int i=0;i<ids.length;i++)if(ids[i]!=null){mc.getTextureManager().release(ids[i]);ids[i]=null;}
        java.util.Arrays.fill(fades,null);java.util.Arrays.fill(current,null);mc.getSoundManager().stop(VOICE,null);speakingUntil=0;
    }
    static void install(int form,int[] pixels){
        if(pixels==null)return;
        var from=current[form]==null?java.util.Arrays.copyOf(pixels,4096):current[form].clone();
        int[] to=java.util.Arrays.copyOfRange(pixels,4096,8192);
        if(java.util.Arrays.equals(from,to) && ids[form]!=null)return;
        var id=Identifier.parse("the_observer:runtime/forme_"+form);
        var tex=new DynamicTexture("Nacre · atlas",64,64,true);
        current[form]=from.clone();fades[form]=new Fade(tex,from,to,0);
        tick();Minecraft.getInstance().getTextureManager().register(id,tex);ids[form]=id;
    }
    static void tick(){
        for(int form=0;form<fades.length;form++){
            var f=fades[form];if(f==null)continue;
            int n=f.step+1;
            for(int i=0;i<4096;i++){
                int a=f.from[i],b=f.to[i];
                int r=((a>>16&255)*(16-n)+(b>>16&255)*n)/16;
                int g=((a>>8&255)*(16-n)+(b>>8&255)*n)/16;
                int blue=((a&255)*(16-n)+(b&255)*n)/16;
                int c=0xff000000|r<<16|g<<8|blue;current[form][i]=c;
                f.texture.getPixels().setPixel(i%64,i/64,c);
            }
            f.texture.upload();fades[form]=n==16?null:new Fade(f.texture,f.from,f.to,n);
        }
    }
    static void play(byte[] bytes,Vec3 pos,int gain,int entity){
        if(bytes==null||gain<=0)return;
        var mc=Minecraft.getInstance();
        mc.getSoundManager().stop(VOICE,null);
        var sound=new AbstractSoundInstance(VOICE,SoundSource.HOSTILE,RandomSource.create()){
            {x=pos.x;y=pos.y;z=pos.z;this.volume=gain*.007f;}
            @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library,Sound sound,boolean loop){
                return CompletableFuture.completedFuture(new AudioStream(){
                    int offset;
                    public AudioFormat getFormat(){return new AudioFormat(24000,16,1,true,false);}
                    public ByteBuffer read(int size){
                        int n=Math.min(size,bytes.length-offset);if(n<=0)return null;
                        var buffer=ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder());
                        buffer.put(bytes,offset,n).flip();offset+=n;return buffer;
                    }
                    public void close(){offset=bytes.length;}
                });
            }
        };
        speakerId=entity;speakingUntil=System.nanoTime()+bytes.length*1_000_000_000L/48000;
        mc.getSoundManager().play(sound);
    }
}
