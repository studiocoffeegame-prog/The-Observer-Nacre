package net.mcreator.theobserver.client;

import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Decodes generated media into the two formats used by the renderer and OpenAL. */
final class SignalCodec {
    static int[] atlas(byte[] raw,String file) throws IOException {
        BufferedImage source;
        try(var in=new MemoryCacheImageInputStream(new ByteArrayInputStream(raw))){
            var readers=ImageIO.getImageReadersByFormatName("png");var reader=readers.next();
            try{
                reader.setInput(in);
                if(reader.getWidth(0)!=1024||reader.getHeight(0)!=1024)throw new IOException("Format");
                var param=reader.getDefaultReadParam();param.setSourceSubsampling(8,8,0,0);source=reader.read(0,param);
            }finally{reader.dispose();}
        }
        if(!java.util.Set.of("observer_receiver","observer_estran","observer_abysses").contains(file))throw new IOException("Atlas");
        try(var in=SignalCodec.class.getResourceAsStream("/assets/the_observer/textures/entities/"+file+".png")){
            if(in==null)throw new IOException();
            var atlas=ImageIO.read(in);
            int[] from=atlas.getRGB(0,0,64,64,null,0,64);
            tile(atlas,source,8,8,8,8,1);tile(atlas,source,20,20,8,12,.56);
            tile(atlas,source,0,8,8,8,.5);tile(atlas,source,16,8,8,8,.5);
            int[] pair=java.util.Arrays.copyOf(from,8192);atlas.getRGB(0,0,64,64,pair,4096,64);return pair;
        }
    }
    private static void tile(BufferedImage atlas,BufferedImage src,int u,int v,int w,int h,double gain){
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int r=0,g=0,b=0;
            for(int dy=0;dy<4;dy++)for(int dx=0;dx<4;dx++){
                int c=src.getRGB((4*x+dx)*src.getWidth()/(4*w),(4*y+dy)*src.getHeight()/(4*h));
                r+=c>>16&255;g+=c>>8&255;b+=c&255;
            }
            atlas.setRGB(u+x,v+y,0xff000000 | ((int)(r*gain/16)&248)<<16 | ((int)(g*gain/16)&248)<<8 | ((int)(b*gain/16)&248));
        }
    }
    static byte[] filter(byte[] dry)throws IOException{
        if(dry.length<2 || dry.length%2!=0)throw new IOException();
        byte[] wet=new byte[dry.length+4800];double low=0;
        for(int n=0;n<wet.length;n+=2){
            double sample=n<dry.length?(short)((dry[n]&255)|dry[n+1]<<8):0;
            if(n>=4224 && n-4224<dry.length)sample+=.16*(short)((dry[n-4224]&255)|dry[n-4223]<<8);
            low+=(sample-low)*.51;
            int out=(int)(15000*Math.tanh(low/18000)*(1+.018*Math.sin(n*.013)));
            wet[n]=(byte)out;wet[n+1]=(byte)(out>>8);
        }
        return wet;
    }
}
