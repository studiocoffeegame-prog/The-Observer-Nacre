package net.mcreator.theobserver.client.renderer;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.Identifier;

/** Reads the rotation-channel subset of the Blockbench Bedrock animation format. */
final class JointClips {
    private record Key(float time,float x,float y,float z){}
    private record Clip(float length,boolean loop,Map<String,List<Key>> tracks){}
    private final Map<String,Clip> clips=new HashMap<>();

    JointClips(){
        var asset=Identifier.fromNamespaceAndPath("the_observer","animations/receiver.animation.json");
        try(var reader=Minecraft.getInstance().getResourceManager().openAsReader(asset)){
            var root=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
            for(var entry:root.entrySet()){
                var def=entry.getValue().getAsJsonObject();
                Map<String,List<Key>> tracks=new HashMap<>();
                for(var bone:def.getAsJsonObject("bones").entrySet()){
                    List<Key> keys=new ArrayList<>();
                    var rotations=bone.getValue().getAsJsonObject().getAsJsonObject("rotation");
                    for(var k:rotations.entrySet()){
                        var xyz=k.getValue().getAsJsonArray();
                        keys.add(new Key(Float.parseFloat(k.getKey()),radians(xyz,0),radians(xyz,1),radians(xyz,2)));
                    }
                    keys.sort(Comparator.comparingDouble(Key::time));
                    if(!keys.isEmpty())tracks.put(bone.getKey(),List.copyOf(keys));
                }
                clips.put(entry.getKey().replace("animation.observer.",""),new Clip(def.get("animation_length").getAsFloat(),
                        def.get("loop").getAsBoolean(),Map.copyOf(tracks)));
            }
        }catch(IOException | RuntimeException ex){net.mcreator.theobserver.TheObserverMod.LOGGER.warn("Animation du Veilleur illisible",ex);}
    }
    private static float radians(JsonArray a,int i){return (float)Math.toRadians(a.get(i).getAsFloat());}
    void apply(String name,float seconds,Map<String,ModelPart> rig){
        Clip clip=clips.get(name);
        if(clip==null || clip.length<=0)return;
        float t=clip.loop?seconds%clip.length:Math.min(seconds,clip.length);
        for(var track:clip.tracks.entrySet()){
            ModelPart part=rig.get(track.getKey());
            if(part==null)continue;
            List<Key> keys=track.getValue();
            Key from=keys.getFirst(),to=from;
            for(var key:keys){to=key;if(key.time>=t)break;from=key;}
            float u=to.time==from.time?0:Math.clamp((t-from.time)/(to.time-from.time),0f,1f);
            float w=u*u*(3-2*u);
            part.xRot+=from.x+(to.x-from.x)*w;
            part.yRot+=from.y+(to.y-from.y)*w;
            part.zRot+=from.z+(to.z-from.z)*w;
        }
    }
}
