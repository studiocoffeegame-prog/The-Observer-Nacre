package net.mcreator.theobserver.horror;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.mcreator.theobserver.entity.ObserverEntity;
import net.mcreator.theobserver.registry.TheObserverModBlocks;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static net.mcreator.theobserver.horror.ScenarioPhase.*;
import static net.mcreator.theobserver.horror.HorrorSounds.Cue;

public final class ScenarioManager {
    private static final Map<UUID, Session> sessions = new HashMap<>();
    private record Invitation(ServerLevel level, BlockPos terminal, String action, boolean openDesk, long expires) {}
    private static final Map<UUID, Invitation> invitations = new HashMap<>();
    private static final String[] messages = {
        "L’archive contient deux silhouettes.", "La seconde a ta démarche.", "Elle s’est retournée avant toi."
    };
    private static final class Session {
        final ServerLevel level;
        final BlockPos terminal;
        final PlayerHistoryManager history = new PlayerHistoryManager();
        ScenarioPhase phase = OBSERVATION;
        long due;
        int message, cursor, encounters, actions;
        long nextBeat, deadline;
        int ticket,form=-1;
        net.minecraft.nbt.CompoundTag restoredInterview;
        String context="SURFACE";
        VeilleEvent last=VeilleEvent.SILENCE;
        UUID distant;
        long retreat;
        ServerPlayer owner;
        Interview interview;
        boolean sealed, previewCapture, metReplay, withdrawing;
        UUID actor;
        List<PlayerHistoryManager.Frame> frames = List.of();
        Session(ServerLevel level, BlockPos terminal) {
            this.level = level;
            this.terminal = terminal;
            nextBeat=level.getGameTime()+1400+level.getRandom().nextInt(800);
            due = level.getGameTime() + 12000 + level.getRandom().nextInt(6001);
        }
        void animate(String clip){
            if(actor!=null && level.getEntity(actor) instanceof ObserverEntity figure)figure.playClip(clip);
        }
        void clearActor() { ObserverApparition.clear(level,distant);distant=null; ObserverApparition.clear(level, actor); actor = null; }
    }
    public static void interact(ServerPlayer p){
        var s=sessions.get(p.getUUID());
        if(s!=null && s.phase==OBSERVATION){s.history.interaction();s.actions=Math.min(999,s.actions+1);}
    }
    public static void answer(ServerPlayer p, ServerLevel level, BlockPos pos) {
        invite(p, level, pos.immutable(), "start", false);
    }
    private static void invite(ServerPlayer p, ServerLevel level, BlockPos pos, String action, boolean openDesk) {
        invitations.put(p.getUUID(), new Invitation(level,pos,action,openDesk,level.getGameTime()+2400));
        updateLamp(level,pos);
        TerminalSignal.send(p,"notice","");
    }
    private static boolean available(Invitation invite, ServerPlayer player) {
        return player!=null && player.level()==invite.level && invite.level.getGameTime()<invite.expires
                && (invite.terminal==null || invite.level.hasChunkAt(invite.terminal) && invite.level.getBlockState(invite.terminal).is(TheObserverModBlocks.TERMINAL.get()));
    }
    private static int accept(ServerPlayer p) {
        var invite=invitations.remove(p.getUUID());
        if(invite==null || !available(invite,p))return 0;
        if(sessions.containsKey(p.getUUID()))stop(p);
        var s = new Session(invite.level, invite.terminal);
        s.owner=p;
        sessions.put(p.getUUID(), s);
        updateLamp(s.level,s.terminal);
        TerminalSignal.send(p,"start","");
        TerminalDialogue.send(p, "Relais ouvert. Accroupis-toi et regarde une silhouette pour la dissiper. L règle la veille. F8 coupe le signal.");
        var memory=memory(p);
        if(!memory.contains("NacreEdition"))memory.putInt("NacreEdition",s.level.getRandom().nextInt(256));
        if(!memory.contains("NacreShelf"))memory.putString("NacreShelf",UUID.randomUUID().toString());
        TerminalSignal.send(p,"shelf",memory.getStringOr("NacreShelf",""));
        TerminalSignal.send(p,"edition",Integer.toString(memory.getIntOr("NacreEdition",0)));
        if(invite.action.equals("start"))resume(p,s);
        if(!invite.action.equals("start"))command(p,invite.action);
        if(invite.openDesk)openDesk(p,s);
        return 1;
    }
    public static void open(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if(sessions.containsKey(p.getUUID())){openDesk(p,sessions.get(p.getUUID()));TerminalSignal.send(p,"audio","KEY "+(pos.getX()+.5)+" "+(pos.getY()+.5)+" "+(pos.getZ()+.5));}
        else invite(p,level,pos.immutable(),"start",true);
    }
    private static void openDesk(ServerPlayer p,Session s){
        switch(s.phase){
            case INTERVIEW -> TerminalSignal.send(p,"question",s.interview.question());
            case GESTURE -> TerminalSignal.send(p,"gesture","");
            case TRANSFORMATION -> TerminalSignal.send(p,"transform","");
            default -> TerminalSignal.send(p,"desktop","");
        }
    }
    public static void updateLamp(ServerLevel level,BlockPos pos){
        if(pos==null || !level.hasChunkAt(pos))return;
        var state=level.getBlockState(pos);
        if(!state.is(TheObserverModBlocks.TERMINAL.get()))return;
        boolean powered=activeAt(level,pos);
        boolean ringing=invitations.values().stream().anyMatch(i->i.level==level && pos.equals(i.terminal) && level.getGameTime()<i.expires);
        var next=state.setValue(net.mcreator.theobserver.block.ComputerBlock.POWERED,powered)
                .setValue(net.mcreator.theobserver.block.ComputerBlock.RINGING,ringing);
        if(next!=state)level.setBlock(pos,next,net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        if((powered||ringing) && !level.getBlockTicks().hasScheduledTick(pos,state.getBlock()))level.scheduleTick(pos,state.getBlock(),40);
    }
    public static boolean activeAt(ServerLevel l, BlockPos pos) {
        return sessions.values().stream().anyMatch(s -> s.level == l && pos.equals(s.terminal));
    }
    public static void stop(ServerPlayer p) {
        invitations.remove(p.getUUID());
        var s = sessions.remove(p.getUUID());
        TerminalSignal.send(p,"stop","");
        if (s != null) {
            checkpoint(p,s);s.clearActor();updateLamp(s.level,s.terminal);
            TerminalDialogue.actionBar(p, "");
        }
    }
    static int command(ServerPlayer p, String name) {
        var s = sessions.get(p.getUUID());
        switch (name) {
            case "stop", "reset" -> { stop(p);if(name.equals("reset"))memory(p).remove("NacreWatch"); TerminalDialogue.send(p,"Signal coupé."); return 1; }
            case "accept" -> {return accept(p);}
            case "start" -> {invite(p,(ServerLevel)p.level(),null,"start",false);return 1;}
            case "files" -> { TerminalDialogue.send(p,"journal.txt • replay.log • signal.dat"); return 1; }
            case "debug", "status" -> {
                String state="Hors ligne.";
                if(s!=null){
                    String wait=s.due==Long.MAX_VALUE?"entrée attendue":Math.max(0,s.due-s.level.getGameTime())/20+" s";
                    state=s.phase+" • "+s.history.size()+" échantillons • "+wait;
                }
                TerminalDialogue.send(p,state);
                TerminalSignal.send(p,"terminalLog",state);
                return 1;
            }
        }
        if (s == null && List.of("hands","next","mask").contains(name)) return 0;
        if (s == null) {invite(p,(ServerLevel)p.level(),null,name,false);return 1;}
        switch (name) {
            case "replay" -> {
                if(s.history.size()<4){
                    s.clearActor(); s.phase=OBSERVATION;s.previewCapture=true;s.due=s.level.getGameTime()+80;
                    TerminalDialogue.send(p,"Diagnostic du double. Marche pendant quatre secondes.");
                } else enter(p,s,REPLAY,true);
            }
            case "spawn" -> enter(p,s,APPARITION,true);
            case "glitch" -> enter(p,s,CORRUPTION,true);
            case "messages" -> enter(p,s,MESSAGES,true);
            case "transform" -> enter(p,s,TRANSFORMATION,true);
            case "gesture" -> enter(p,s,GESTURE,true);
            case "final" -> enter(p,s,INTERVIEW,true);
            case "hands" -> {
                if (s.phase != GESTURE) return 0;
                TerminalDialogue.send(p,"Le signal reconnaît tes mains.");
                enter(p,s,INTERVIEW,false);
            }
            case "jumpscare" -> { cue(p,s,Cue.JUMPSCARE_ECHO); TerminalDialogue.actionBar(p,"DERRIÈRE L’ÉCRAN"); }
            case "mask" -> {
                if (s.phase != TRANSFORMATION || s.sealed) return 0;
                s.sealed=true;s.animate("mue");
                s.due=s.level.getGameTime()+100;
                if(s.actor!=null && s.level.getEntity(s.actor) instanceof ObserverEntity a){
                    a.setAppearanceOwner(-p.getId());
                    TerminalSignal.send(p,"camera",Integer.toString(a.getId()));
                }
                cue(p,s,Cue.TRANSITION);
            }
            case "next" -> advance(p,s,true);
        }
        return 1;
    }
    static int reply(ServerPlayer p, String text) {
        var s = sessions.get(p.getUUID());
        if (s == null || s.phase != INTERVIEW || text.isBlank()) return 0;
        s.animate("reponse");
        TerminalDialogue.send(p,s.interview.answer(text));
        s.due=Long.MAX_VALUE;
        if (s.interview.complete()) enter(p,s,TRANSFORMATION,false);
        else {
            TerminalDialogue.send(p,s.interview.question());
            TerminalSignal.send(p,"question",s.interview.question());
        }
        return 1;
    }
    private static void cue(ServerPlayer p, Session s, Cue cue) {
        var actor=s.actor==null?null:s.level.getEntity(s.actor);
        var pos=actor==null?p.position():actor.position();
        if(actor==null && (cue==Cue.FOOTSTEP_FAR || cue==Cue.WOOD_CREAK || cue==Cue.WHISPER)){
            double angle=s.level.getRandom().nextDouble()*Math.PI*2;pos=pos.add(7*Math.cos(angle),0,7*Math.sin(angle));
        }
        TerminalSignal.send(p,"audio",cue.name()+" "+pos.x+" "+pos.y+" "+pos.z);
    }
    private static void finish(ServerPlayer p, Session s) {
        stop(p);
        memory(p).remove("NacreWatch");
        cue(p,s,Cue.FINALE);
        TerminalDialogue.send(p,"Le masque se fige. Le dernier fichier s’efface.");
    }
    private static void enter(ServerPlayer p, Session s, ScenarioPhase phase, boolean preview) {
        s.clearActor();
        s.frames = List.of();
        s.phase = phase;s.withdrawing=false;s.ticket=0;
        long now = s.level.getGameTime();
        switch (phase) {
            case REPLAY -> {
                s.frames = s.history.playback(now,preview);
                s.cursor = 0;
                s.metReplay=preview;
                if (!s.frames.isEmpty()) {
                    s.actor = ObserverApparition.replay(s.level,s.frames.getFirst().position());
                    if(s.actor!=null && s.level.getEntity(s.actor) instanceof ObserverEntity a) a.setAppearanceOwner(p.getId());
                }
                else TerminalDialogue.send(p,"Archive vide. Déplace-toi quelques secondes puis relance la lecture.");
                if(!s.frames.isEmpty() && !preview){
                    var origin=s.frames.getFirst().position();
                    TerminalDialogue.send(p,"Archive localisée près de "+(int)origin.x+", "+(int)origin.y+", "+(int)origin.z+".");
                    s.due=now+2400;
                }else s.due = now + Math.max(40,s.frames.size()*5);
            }
            case MESSAGES -> { s.message = 0; s.due = now + 20; }
            case APPARITION -> { s.actor = ObserverApparition.show(s.level,p); cue(p,s,Cue.REVEAL); s.due = now+ObserverConfig.ticks("apparitionSeconds",18); }
            case CORRUPTION -> { TerminalSignal.send(p,"glitch","IL T’A VU"); TerminalDialogue.actionBar(p,"IL T’A VU"); cue(p,s,Cue.DISTORTION); s.due = now+ObserverConfig.ticks("reappearanceSeconds",8); }
            case GESTURE -> {
                s.actor = ObserverApparition.show(s.level,p);
                s.animate("geste");
                TerminalSignal.send(p,"gesture","");
                TerminalDialogue.send(p,"Le terminal attend un geste. Le bouton de la station suffit.");
                s.due = now+ObserverConfig.ticks("gestureSeconds",30);
            }
            case INTERVIEW -> {
                TerminalSignal.send(p,"dismiss","");
                s.interview=new Interview();
                if(s.restoredInterview!=null){s.interview.restore(s.restoredInterview);s.restoredInterview=null;}
                s.actor=ObserverApparition.show(s.level,p);
                s.animate("ecoute");
                cue(p,s,Cue.CINEMATIC);
                if(s.actor!=null && s.level.getEntity(s.actor) instanceof ObserverEntity a)
                    TerminalSignal.send(p,"camera",Integer.toString(a.getId()));
                s.due=now+100;
                TerminalDialogue.send(p,s.interview.question());
            }
            case TRANSFORMATION -> {
                s.sealed=false;
                TerminalSignal.send(p,"transform","");
                s.actor = ObserverApparition.show(s.level,p);
                cue(p,s,Cue.TRANSITION);
                TerminalDialogue.send(p,"Le masque attend. Ouvre le dernier fichier et scelle-le au terminal.");
                s.due=Long.MAX_VALUE;
            }
            case OBSERVATION -> throw new IllegalArgumentException("Use start");
        }
        if(s.actor!=null && s.level.getEntity(s.actor) instanceof ObserverEntity a && phase!=REPLAY){
            a.setForm(s.form>=0?s.form:Math.min(2,s.encounters/2));
            TerminalSignal.send(p,"manifest",Integer.toString(a.getId()));
        }
    }
    private static void advance(ServerPlayer p, Session s, boolean preview) {
        switch (s.phase) {
            case OBSERVATION -> enter(p,s,REPLAY,preview || s.previewCapture);
            case REPLAY -> enter(p,s,MESSAGES,preview);
            case MESSAGES -> {
                if (s.message == messages.length) enter(p,s,APPARITION,preview);
                else {
                    TerminalSignal.send(p,"mail",messages[s.message]);
                    TerminalDialogue.send(p,messages[s.message++]);
                    cue(p,s,Cue.NOTIFICATION);
                    s.due=s.level.getGameTime()+80+s.level.getRandom().nextInt(181);
                }
            }
            case APPARITION -> { cue(p,s,Cue.VANISH); enter(p,s,CORRUPTION,preview); }
            case CORRUPTION -> enter(p,s,GESTURE,preview);
            case GESTURE -> { if (!preview) cue(p,s,Cue.BREATH); enter(p,s,INTERVIEW,preview); }
            case INTERVIEW -> {
                TerminalSignal.send(p,"question",s.interview.question());
                s.due=Long.MAX_VALUE;
            }
            case TRANSFORMATION -> finish(p,s);
        }
    }
    public static void serverTick(ServerTickEvent.Post event) {
        var players=event.getServer().getPlayerList();
        invitations.entrySet().removeIf(entry -> !available(entry.getValue(),players.getPlayer(entry.getKey())));
        for (UUID id : List.copyOf(sessions.keySet())) {
            var p=players.getPlayer(id);
            var s=sessions.get(id);
            if (p == null || p.level()!=s.level || s.terminal!=null && s.level.hasChunkAt(s.terminal) && !s.level.getBlockState(s.terminal).is(TheObserverModBlocks.TERMINAL.get())) {
                if(p!=null)stop(p);else{s.clearActor();sessions.remove(id);}
                continue;
            }
            s.owner=p;
            if(!p.isAlive()){stop(p);continue;}
            long now=s.level.getGameTime();
            if(now%80==0)checkpoint(p,s);
            if (s.phase==OBSERVATION && now%5==0) {
                s.history.sample(p,now);
            }
            if(now%5==0 && s.phase!=REPLAY)directorTick(p,s,now);
            if(s.phase==REPLAY && !s.metReplay && !s.frames.isEmpty() && now%10==0){
                if((s.actor==null || s.level.getEntity(s.actor)==null) && s.level.hasChunkAt(BlockPos.containing(s.frames.getFirst().position()))){
                    s.actor=ObserverApparition.replay(s.level,s.frames.getFirst().position());
                    if(s.actor!=null && s.level.getEntity(s.actor) instanceof ObserverEntity a)a.setAppearanceOwner(p.getId());
                }
                if(s.actor!=null && ObserverApparition.observed(s.level,p,s.actor)){
                    s.metReplay=true;
                    s.due=now+s.frames.size()*5;
                }
            }
            if (s.phase==REPLAY && s.metReplay && now%5==0 && s.cursor<s.frames.size() && s.actor!=null
                    && s.level.getEntity(s.actor) instanceof ObserverEntity actor) {
                var f=s.frames.get(s.cursor++);
                if(s.level.hasChunkAt(BlockPos.containing(f.position()))) {
                    actor.setPos(f.position().x,f.position().y,f.position().z);
                    actor.setYRot(f.yaw()); actor.setXRot(f.pitch()); actor.setYHeadRot(f.head());
                    actor.setShiftKeyDown(f.crouching());
                    actor.setItemSlot(EquipmentSlot.MAINHAND,f.mainHand().copy());
                    actor.setItemSlot(EquipmentSlot.OFFHAND,f.offHand().copy());
                    if(f.swinging() || f.interacted()) actor.swing(InteractionHand.MAIN_HAND);
                }
            }
            if(s.phase==APPARITION && s.actor!=null && s.level.getEntity(s.actor) instanceof ObserverEntity watcher){
                var delta=p.getEyePosition().subtract(watcher.getEyePosition());
                float target=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
                watcher.setYHeadRot(net.minecraft.util.Mth.approachDegrees(watcher.getYHeadRot(),target,1.5f));
            }
            if(s.phase==APPARITION && !s.withdrawing && (now>=s.due || ObserverApparition.observed(s.level,p,s.actor))){
                s.withdrawing=true;s.animate("extinction");s.due=now+18;
            }else if(now>=s.due)advance(p,s,false);
        }
    }
    private static net.minecraft.nbt.CompoundTag memory(ServerPlayer p){
        var root=p.getPersistentData();
        var data=root.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if(data.isPresent())return data.get();
        var fresh=new net.minecraft.nbt.CompoundTag();root.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG,fresh);return fresh;
    }
    private static void checkpoint(ServerPlayer p,Session s){
        var tag=new net.minecraft.nbt.CompoundTag();
        tag.putString("phase",s.phase.name());
        long left=s.due==Long.MAX_VALUE?-1:Math.max(1,s.due-s.level.getGameTime());
        tag.putLong("left",left);tag.putInt("message",s.message);
        tag.putInt("form",s.form);tag.putInt("encounters",s.encounters);tag.putInt("actions",s.actions);
        tag.putString("last",s.last.name());tag.putBoolean("sealed",s.sealed);
        if(s.interview!=null)s.interview.save(tag);
        memory(p).put("NacreWatch",tag);
    }
    public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            var s=sessions.remove(p.getUUID());invitations.remove(p.getUUID());
            if(s!=null){checkpoint(p,s);s.clearActor();}
        }
    }
    private static void resume(ServerPlayer p,Session s){
        var data=memory(p).getCompound("NacreWatch");
        if(data.isEmpty())return;
        var tag=data.get();
        ScenarioPhase phase;
        try{phase=ScenarioPhase.valueOf(tag.getStringOr("phase","OBSERVATION"));
            s.last=VeilleEvent.valueOf(tag.getStringOr("last","SILENCE"));}
        catch(IllegalArgumentException ex){return;}
        s.form=Math.clamp(tag.getIntOr("form",-1),-1,2);
        s.actions=Math.clamp(tag.getIntOr("actions",0),0,999);
        s.encounters=Math.clamp(tag.getIntOr("encounters",0),0,999);
        if(phase==REPLAY){
            // A historical double belongs to its original dimension. Record a fresh local excerpt.
            s.previewCapture=true;s.due=s.level.getGameTime()+100;return;
        }
        if(phase==INTERVIEW)s.restoredInterview=tag;
        if(phase!=OBSERVATION)enter(p,s,phase,false);
        s.message=Math.clamp(tag.getIntOr("message",0),0,messages.length);
        if(phase==INTERVIEW && tag.getLongOr("left",100)<0)TerminalSignal.send(p,"question",s.interview.question());
        if(phase==TRANSFORMATION && tag.getBooleanOr("sealed",false)){command(p,"mask");return;}
        long left=tag.getLongOr("left",100);
        s.due=left<0?Long.MAX_VALUE:s.level.getGameTime()+Math.clamp(left,1L,18000L);
    }
    private static void directorTick(ServerPlayer p,Session s,long now){
        if(s.distant!=null && (now>=s.retreat || p.isShiftKeyDown() && ObserverApparition.observed(s.level,p,s.distant))){
            ObserverApparition.clear(s.level,s.distant);s.distant=null;
        }
        if(s.ticket!=0 && now>=s.deadline){resolve(p,s,localBeat(s));return;}
        if(now<s.nextBeat || s.ticket!=0 || p.isSpectator() || !p.isAlive() || p.isSleeping() || p.hurtTime>0)return;
        s.context=!s.level.canSeeSky(p.blockPosition())?"SHELTER":s.level.isBrightOutside()?"SURFACE":"NIGHT";
        s.nextBeat=now+1600+s.level.getRandom().nextInt(2000);
        s.ticket=1+s.level.getRandom().nextInt(1000000000);
        s.deadline=now+240;
        TerminalSignal.send(p,"direct",s.ticket+" "+s.context+" "+(p.isSprinting()?"RUN":p.isShiftKeyDown()?"CROUCH":s.actions>5?"BUILD":"WALK")+" "+s.last+" "+Math.min(3,s.encounters));
    }
    private static VeilleEvent localBeat(Session s){
        VeilleEvent[] pool=s.context.equals("SHELTER")?
                new VeilleEvent[]{VeilleEvent.SILENCE,VeilleEvent.CREAK,VeilleEvent.WHISPER,VeilleEvent.FOOTSTEPS}:
                new VeilleEvent[]{VeilleEvent.FOOTSTEPS,VeilleEvent.WATCH,VeilleEvent.PORTRAIT,VeilleEvent.SILENCE};
        int i=s.level.getRandom().nextInt(pool.length);
        return pool[i]==s.last?pool[(i+1)%pool.length]:pool[i];
    }
    static int choose(ServerPlayer p,int ticket,String name,int form){
        var s=sessions.get(p.getUUID());
        if(s==null || s.ticket!=ticket || s.phase==REPLAY || s.level!=p.level() || s.level.getGameTime()>=s.deadline)return 0;
        try{
            var selected=VeilleEvent.valueOf(name);s.form=form;
            if(s.actor!=null && s.level.getEntity(s.actor) instanceof ObserverEntity a)a.setForm(form);
            resolve(p,s,selected);
            if(s.last==selected)TerminalSignal.send(p,"enact",Integer.toString(ticket));
            else TerminalSignal.send(p,"trace",s.last.name()+" "+Math.min(3,s.encounters));
            return 1;
        }
        catch(IllegalArgumentException ex){return 0;}
    }
    private static void resolve(ServerPlayer p,Session s,VeilleEvent event){
        boolean local=s.ticket!=0 && s.level.getGameTime()>=s.deadline;
        s.ticket=0;
        if(event==s.last && event!=VeilleEvent.SILENCE)event=localBeat(s);
        boolean interlude=s.phase==OBSERVATION || s.phase==MESSAGES;
        if((!interlude || p.isShiftKeyDown()) && (event==VeilleEvent.WATCH || event==VeilleEvent.PORTRAIT))event=VeilleEvent.SILENCE;
        s.last=event;s.encounters=Math.min(999,s.encounters+1);
        switch(event){
            case SILENCE -> { }
            case FOOTSTEPS -> cue(p,s,Cue.FOOTSTEP_FAR);
            case CREAK -> cue(p,s,Cue.WOOD_CREAK);
            case WHISPER -> {cue(p,s,Cue.WHISPER);TerminalSignal.send(p,"mail","Le registre porte un pli neuf. Quelqu’un a tourné la page.");}
            case WATCH,PORTRAIT -> {
                s.distant=ObserverApparition.distant(s.level,p);s.retreat=s.level.getGameTime()+120;
                if(s.distant!=null && s.level.getEntity(s.distant) instanceof ObserverEntity a){
                    a.setForm(s.form>=0?s.form:Math.min(2,s.encounters/2));
                    TerminalSignal.send(p,"manifest",Integer.toString(a.getId()));
                    if(event==VeilleEvent.PORTRAIT)TerminalSignal.send(p,"portrait",Integer.toString(a.getId()));
                }
            }
        }
        s.actions=0;
        if(local)TerminalSignal.send(p,"trace",event.name()+" "+Math.min(3,s.encounters));
        checkpoint(p,s);
    }
    public static void shutdown(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        sessions.values().forEach(s->{checkpoint(s.owner,s);s.clearActor();});
        sessions.clear();
        invitations.clear();
    }
}
