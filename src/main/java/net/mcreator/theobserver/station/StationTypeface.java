package net.mcreator.theobserver.station;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;

/** Rasterizes the game's bitmap glyphs into the existing terminal surface. No font assets are redistributed. */
public final class StationTypeface {
    private record Glyph(BufferedImage mask,int width,int ascent,float ratio){}
    private final Map<Integer,Glyph> glyphs=new HashMap<>();
    private final Map<Long,BufferedImage> tinted=new LinkedHashMap<>(256,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Long,BufferedImage> eldest){return size()>1024;}
    };
    public void add(BufferedImage sheet,java.util.List<String> rows,int height,int ascent){
        if(rows.isEmpty()||sheet==null)return;
        int cols=rows.getFirst().codePointCount(0,rows.getFirst().length());
        if(cols==0 || sheet.getWidth()%cols!=0 || sheet.getHeight()%rows.size()!=0)return;
        int w=sheet.getWidth()/cols,h=sheet.getHeight()/rows.size();
        for(int row=0;row<rows.size();row++){
            int[] codes=rows.get(row).codePoints().toArray();
            for(int i=0;i<Math.min(cols,codes.length);i++){
                int ch=codes[i];
                if(ch<33 || ch>0x219f || glyphs.containsKey(ch))continue;
                var mask=sheet.getSubimage(i*w,row*h,w,h);
                int advance=w;
                while(advance>0){
                    boolean ink=false;
                    for(int y=0;y<h;y++)if(mask.getRGB(advance-1,y)>>>24!=0){ink=true;break;}
                    if(ink)break;advance--;
                }
                if(advance>0)glyphs.put(ch,new Glyph(mask,advance,ascent,height/(float)h));
            }
        }
    }
    int paint(Graphics2D g,String text,int x,int baseline,Font font,Color color){
        float scale=font.getSize2D()/11f,pen=x;
        for(int at=0;at<text.length();){
            int code=text.codePointAt(at);at+=Character.charCount(code);
            if(code==32){pen+=4*scale;continue;}
            Glyph glyph=glyphs.get(code);
            if(glyph==null){
                String fallback=Character.toString(code);
                if(color!=null){g.setFont(font);g.setColor(color);g.drawString(fallback,Math.round(pen),baseline);}
                pen+=g.getFontMetrics(font).stringWidth(fallback);continue;
            }
            float px=scale*glyph.ratio;
            if(color!=null){
                long key=((long)color.getRGB()<<32)|code;
                var tile=tinted.get(key);
                if(tile==null){
                    tile=new BufferedImage(glyph.width,glyph.mask.getHeight(),BufferedImage.TYPE_INT_ARGB);
                    for(int yy=0;yy<tile.getHeight();yy++)for(int xx=0;xx<tile.getWidth();xx++)
                        tile.setRGB(xx,yy,(glyph.mask.getRGB(xx,yy)&0xff000000)|(color.getRGB()&0xffffff));
                    tinted.put(key,tile);
                }
                int left=Math.round(pen),top=baseline-Math.round(glyph.ascent*scale);
                int ww=Math.max(1,Math.round(glyph.width*px)),hh=Math.max(1,Math.round(tile.getHeight()*px));
                g.drawImage(tile,left,top,ww,hh,null);
                if(font.isBold())g.drawImage(tile,left+1,top,ww,hh,null);
            }
            pen+=(glyph.width*glyph.ratio+1)*scale+(font.isBold()?1:0);
        }
        return Math.round(pen-x);
    }
}
