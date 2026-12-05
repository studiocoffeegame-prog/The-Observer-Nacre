package net.mcreator.theobserver.client;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Properties;
import java.nio.file.*;
import java.io.IOException;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.mcreator.theobserver.horror.HorrorSounds.Cue;
import net.mcreator.theobserver.horror.TerminalSignal;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="the_observer", value=Dist.CLIENT)
public final class SettingsScreen {
    private static final KeyMapping SETTINGS = new KeyMapping("key.the_observer.settings", GLFW.GLFW_KEY_L, KeyMapping.Category.MISC);
    private static final KeyMapping STOP = new KeyMapping("key.the_observer.stop", GLFW.GLFW_KEY_F8, KeyMapping.Category.MISC);
    private static final ArrayDeque<String> mail = new ArrayDeque<>();
    private static final Properties options = new Properties();
    private static final Path config = FMLPaths.CONFIGDIR.get().resolve("the_observer.properties");
    private static String question="";
    private static boolean loaded,cutOff,approved,offered,pendingStart,openCv,busy;
    private static String nextPage="",liveAction="";
    private static BlockPos requestedMirror;
    private static Screen permissionDialog;
    private static int volume=50, shock=50, visuals=50;
    private static boolean notices=true,cinema=true,photos=true,images,speech;
    private static int budget=10,edition,requestTicket,sceneTicket;
    private static long nextRemote;
    private static OpenAIService.Scene decision;
    private static boolean relayBusy;
    private static OpenAIService.Framing framing=OpenAIService.Framing.RIVE;
    private static String journal="",previousNote="",clue="La mer me dépose en cristaux sur la vitre.",seal="SEL";
    private static boolean unlocked;
    static OpenAIService.Framing framing(){return framing;}
    static void archive(String text){
        if(mail.size()>=3)mail.removeFirst();mail.addLast(text);
        var mc=Minecraft.getInstance();
        if(notices && mc.player!=null)mc.gui.setOverlayMessage(Component.literal("Nacre · "+text),false);
    }
    static void trySeal(StationScreen desk,String guess){
        if(guess.equalsIgnoreCase(seal)){
            unlocked=true;savePage();desk.log(journal.isEmpty()?"Registre 04 : le premier Veilleur était un reflet sans miroir.":journal);
        }else desk.log("Le sceau ne tourne pas. "+clue);
    }
    private static void savePage(){WatchArchive.save(new WatchArchive.Page(journal,clue,seal,unlocked,previousNote));}
    private static void localTrace(String packet){
        if(!packet.matches("(SILENCE|FOOTSTEPS|CREAK|WATCH|PORTRAIT|WHISPER) [0-3]"))return;
        int chapter=packet.charAt(packet.length()-1)-'0';
        int choice=(edition+chapter+packet.charAt(0))%3;
        previousNote=journal;
        journal=switch(chapter){
            case 0,1->"Registre des marées. Le poste 04 a reçu son premier appel trois heures avant sa mise sous tension.";
            case 2->"Une coquille blanche s’est formée autour du fil coupé. On entend encore le large en l’approchant du verre.";
            default->"Le gardien n’a jamais quitté son quart. Le signal apprend la démarche de ceux qui viennent le relever.";};
        clue=switch(choice){case 0->"La mer me dépose en cristaux sur la vitre.";case 1->"Le sable passé au four me rend transparent.";default->"Orange sous la lime, vert sous la pluie.";};
        seal=new String[]{"SEL","VERRE","CUIVRE"}[choice];unlocked=false;savePage();
        if(!packet.startsWith("SILENCE"))archive("Un feuillet a rejoint le registre. "+clue);
    }
    private static String key(){return apiKey.isEmpty()?System.getenv("OPENAI_API_KEY"):apiKey;}
    private static boolean online(){return approved && !cutOff && allowApi && key()!=null && !key().isBlank();}
    private static void direct(String packet){
        if(!packet.matches("[1-9][0-9]{0,9} (SURFACE|SHELTER|NIGHT) (RUN|CROUCH|BUILD|WALK) (SILENCE|FOOTSTEPS|CREAK|WATCH|PORTRAIT|WHISPER) [0-3]"))return;
        if(!online() || System.nanoTime()<nextRemote)return;
        int split=packet.indexOf(' '),ticket;
        try{ticket=Integer.parseInt(packet.substring(0,split));}catch(NumberFormatException ex){return;}
        requestTicket=ticket;decision=null;nextRemote=System.nanoTime()+60_000_000_000L;
        OpenAIService.direct(key(),budget,packet.substring(split+1),scene->{
            if(scene==null || requestTicket!=ticket || !online())return;
            decision=scene;command("signal "+ticket+" "+scene.event().name()+" "+scene.motif().ordinal());
        });
    }
    private static void enact(String packet){
        if(decision==null || !packet.equals(Integer.toString(requestTicket)) || !online())return;
        var scene=decision;decision=null;requestTicket=0;
        int stamp=++sceneTicket;
        framing=scene.camera();previousNote=journal;journal=scene.journal();clue=scene.clue();seal=scene.seal();unlocked=false;savePage();
        if(scene.event()!=net.mcreator.theobserver.horror.VeilleEvent.SILENCE)archive(scene.line());
        var mc=Minecraft.getInstance();
        int form=scene.motif().ordinal();
        if(cinema && visuals>0 && mc.screen==null && scene.event()==net.mcreator.theobserver.horror.VeilleEvent.WATCH && SignalAtmosphere.actor>=0)
            CinematicManager.start(SignalAtmosphere.actor,visuals);
        if(images)OpenAIService.image(key(),budget,scene.motif(),edition,pixels->{
            if(online()&&images && stamp==sceneTicket)RelayMedia.install(form,pixels);
        });
        if(speech && scene.event()!=net.mcreator.theobserver.horror.VeilleEvent.SILENCE)OpenAIService.voice(key(),budget,scene.line(),scene.motif(),pcm->{
            if(!online()||!speech||mc.player==null||stamp!=sceneTicket)return;
            var actor=mc.level.getEntity(SignalAtmosphere.actor);
            var pos=actor==null?mc.player.position().add(2,0,-2):actor.position();
            RelayMedia.play(pcm,pos,voiceVolume,actor==null?-1:actor.getId());
        });
        float mix=mc.options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.MASTER)*mc.options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.AMBIENT);
        if(scene.event()!=net.mcreator.theobserver.horror.VeilleEvent.SILENCE)DesktopRelay.dispatch(scene.outside(),scene.outside()==OpenAIService.Outside.DOCUMENT?journal:scene.line(),(int)(volume*mix));
    }
    private static boolean allowCamera,allowMicrophone,allowApi;
    private static int camera,voiceVolume=50;
    private static volatile java.util.List<String> cameraNames=java.util.List.of();
    private static volatile boolean scanningCameras;
    private static void refreshCameras(){
        if(scanningCameras || !allowCamera)return;
        scanningCameras=true;
        boolean cv=openCv;
        java.util.concurrent.CompletableFuture.runAsync(()->{
            Process p=null;
            try {
                if(cv){
                    String code="from pygrabber.dshow_graph import FilterGraph; print('\\n'.join(FilterGraph().get_input_devices()))";
                    p=new ProcessBuilder("python","-X","utf8","-c",code).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                }else{
                    try(var in=SettingsScreen.class.getResourceAsStream("/observer_tools/mirror.ps1")){
                        if(in==null)return;
                        String script=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                        p=new ProcessBuilder("powershell.exe","-NoProfile","-NonInteractive","-EncodedCommand",java.util.Base64.getEncoder().encodeToString(script.getBytes(java.nio.charset.StandardCharsets.UTF_16LE))).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                    }
                    try(var stdin=p.getOutputStream()){stdin.write("list\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));}
                }
                if(!p.waitFor(10,java.util.concurrent.TimeUnit.SECONDS))return;
                if(p.exitValue()!=0)return;
                var names=new String(p.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).lines().filter(n->!n.isBlank()).limit(8).toList();
                Minecraft.getInstance().execute(()->{if(allowCamera && openCv==cv){cameraNames=names;if(camera>=names.size())camera=0;}});
            }catch(Exception ignored){}finally{if(p!=null&&p.isAlive())p.destroyForcibly();scanningCameras=false;}
        });
    }
    private static String apiKey="", speaker="Système",microphone="Système";
    private static boolean captions=true;
    private static int level(String key) {
        try { return Math.clamp(Integer.parseInt(options.getProperty(key,"50")),0,100); }
        catch(NumberFormatException e) { return 50; }
    }
    private static void load() {
        if (loaded) return;
        loaded=true;
        if(Files.isRegularFile(config)) try(var in=Files.newInputStream(config)){options.load(in);}
        catch(IOException | IllegalArgumentException e){ net.mcreator.theobserver.TheObserverMod.LOGGER.warn("Réglages Observer illisibles"); }
        volume=level("volume"); shock=level("jumpscare"); visuals=level("visuals");
        camera=options.containsKey("cameraIndex")?Math.clamp(level("cameraIndex"),0,7):0;
        cinema=Boolean.parseBoolean(options.getProperty("cinema","true"));photos=Boolean.parseBoolean(options.getProperty("photos","true"));
        try{budget=Math.clamp(Integer.parseInt(options.getProperty("dailyCents","10")),1,50);}catch(NumberFormatException ex){budget=10;}
        captions=Boolean.parseBoolean(options.getProperty("captions","true"));
        microphone=options.getProperty("microphone","Système");voiceVolume=level("voiceVolume");speaker=options.getProperty("speaker","Système");
        openCv=Boolean.parseBoolean(options.getProperty("openCvMirror",Boolean.toString(!System.getProperty("os.name","").startsWith("Windows"))));
        notices=Boolean.parseBoolean(options.getProperty("notifications","true"));
    }
    private static void save() {
        options.setProperty("cinema",""+cinema);options.setProperty("photos",""+photos);options.setProperty("dailyCents",""+budget);
        options.setProperty("volume",""+volume); options.setProperty("jumpscare",""+shock);
        options.setProperty("visuals",""+visuals); options.setProperty("notifications",""+notices);
        options.setProperty("cameraIndex",""+camera);options.setProperty("voiceVolume",""+voiceVolume);
        options.setProperty("speaker",speaker);options.setProperty("microphone",microphone);options.setProperty("captions",""+captions);
        options.setProperty("openCvMirror",Boolean.toString(openCv));
        try(var out=Files.newOutputStream(config)){options.store(out,"The Observer");}
        catch(IOException e){net.mcreator.theobserver.TheObserverMod.LOGGER.warn("Réglages Observer impossibles à enregistrer");}
    }
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e) {e.register(SETTINGS);e.register(STOP);}
    @SubscribeEvent public static void payloads(RegisterClientPayloadHandlersEvent e) {
        e.register(TerminalSignal.TYPE,(msg,ctx)->receive(msg));
    }
    private static Identifier soundId(Cue cue) {
        return Identifier.fromNamespaceAndPath("the_observer","horror_"+cue.name().toLowerCase(Locale.ROOT));
    }
    private static void receive(TerminalSignal msg) {
        var mc=Minecraft.getInstance();
        if(mc.player==null) return;
        load();
        if(msg.action().equals("notice")){
            pendingStart=true;
            if(approved && !cutOff){command("accept");pendingStart=false;}
            else showNotice();
            return;
        }
        if(msg.action().equals("mirror")){
            try{
                BlockPos pos=BlockPos.of(Long.parseLong(msg.value()));
                if(mc.level!=null && mc.level.getBlockState(pos).is(net.mcreator.theobserver.registry.TheObserverModBlocks.SILVER_MIRROR.get())){
                    requestedMirror=pos;
                    if(approved)openPhysicalMirror();else showNotice();
                }
            }catch(NumberFormatException ignored){}
            return;
        }
        if(msg.action().equals("start")){if(approved)cutOff=false;return;}
        if(!approved && !msg.action().equals("stop")){
            if(msg.action().equals("desktop")){nextPage="boot";showNotice();}
            return;
        }
        if(cutOff && !msg.action().equals("stop") && !msg.action().equals("desktop"))return;
        switch(msg.action()){
            case "shelf" -> WatchArchive.open(msg.value(),page->{
                journal=page.note();previousNote=page.previous();seal=page.seal();clue=page.clue();unlocked=page.open();
            });
            case "trace" -> localTrace(msg.value());
            case "direct" -> direct(msg.value());
            case "enact" -> enact(msg.value());
            case "edition" -> {try{edition=Math.clamp(Integer.parseInt(msg.value()),0,255);}catch(NumberFormatException ignored){}}
            case "manifest" -> {try{SignalAtmosphere.actor=Integer.parseInt(msg.value());}catch(NumberFormatException ignored){}}
            case "portrait" -> {if(photos && cinema && mc.screen==null)try{CinematicManager.start(Integer.parseInt(msg.value()),visuals,true);}catch(NumberFormatException ignored){}}
            case "stop" -> clean();
            case "dismiss" -> {if(mc.screen instanceof StationScreen || mc.screen instanceof OpticsScreen)mc.setScreen(null);}
            case "terminalLog" -> {if(mc.screen instanceof StationScreen desk)desk.log(msg.value());}
            case "audio" -> {
                Cue cue;
                String[] fields=msg.value().split(" ");
                if(fields.length!=4)return;
                try { cue=Cue.valueOf(fields[0]); } catch(IllegalArgumentException ex){return;}
                var sound=BuiltInRegistries.SOUND_EVENT.getValue(soundId(cue));
                float gain=volume*.006f;
                if(cue==Cue.JUMPSCARE || cue==Cue.JUMPSCARE_ECHO) gain*=shock*.01f;
                if(captions && (cue==Cue.BREATH || cue==Cue.FOOTSTEP_FAR || cue==Cue.REVEAL || cue==Cue.VANISH || cue==Cue.WHISPER))
                    mc.gui.setOverlayMessage(Component.translatable("subtitles.the_observer."+cue.name().toLowerCase(Locale.ROOT)),false);
                if(sound!=null && gain>0){
                    try{
                        double x=Double.parseDouble(fields[1]),y=Double.parseDouble(fields[2]),z=Double.parseDouble(fields[3]);
                        mc.getSoundManager().play(new SimpleSoundInstance(soundId(cue),net.minecraft.sounds.SoundSource.HOSTILE,
                                gain,1f,net.minecraft.util.RandomSource.create(),false,0,
                                net.minecraft.client.resources.sounds.SoundInstance.Attenuation.LINEAR,x,y,z,false));
                    }catch(NumberFormatException ignored){}
                }
            }
            case "camera" -> {if(!cinema)return;try{CinematicManager.start(Integer.parseInt(msg.value()),visuals);}catch(NumberFormatException ignored){}}
            case "desktop" -> show("boot");
            case "gesture","transform" -> show(msg.action());
            case "glitch" -> {if(visuals>0) show("glitch");}
            case "question" -> {question=msg.value();show("question");}
            case "mail" -> {
                if(mail.size()==3) mail.removeFirst();
                mail.addLast(msg.value());
                if(notices) mc.gui.setOverlayMessage(Component.literal("Terminal • Nouveau message"),false);
            }
        }
    }
    private static void clean() {
        var mc=Minecraft.getInstance();
        for(Cue cue:Cue.values()) mc.getSoundManager().stop(soundId(cue),null);
        mc.getSoundManager().stop(Identifier.fromNamespaceAndPath("the_observer","terminalsound"),null);
        suspendMedia();relayBusy=false;OpenAIService.cancel();DesktopRelay.reset();RelayMedia.release();SignalAtmosphere.reset();
        WatchArchive.close();decision=null;sceneTicket++;requestTicket=0;CinematicManager.print=null;journal="";previousNote="";unlocked=false;seal="SEL";
        clue="Je laisse des cristaux blancs sur les rochers. Qui suis-je ?";nextRemote=0;framing=OpenAIService.Framing.RIVE;
        pendingStart=false;requestedMirror=null;nextPage="";mail.clear(); question=""; MaskTexture.clear(); CinematicManager.clear();
        if(mc.screen!=null && (mc.screen==permissionDialog || mc.screen instanceof StationScreen || mc.screen instanceof OpticsScreen || mc.screen instanceof RelaySettingsScreen))mc.setScreen(null);
        permissionDialog=null;
    }
    private static void command(String tail) {
        var p=Minecraft.getInstance().player;
        if(p!=null) p.connection.sendCommand("observer "+tail);
    }
    private static void emergency() {approved=false;allowApi=false;allowCamera=false;allowMicrophone=false;images=false;speech=false;apiKey="";cutOff=true;clean();command("stop");}
    private static void show(String page){
        Minecraft.getInstance().setScreen(new StationScreen(page));
    }
    private static void showNotice(){offered=true;show("warning");}
    private static void openPhysicalMirror(){
        BlockPos pos=requestedMirror;requestedMirror=null;
        if(pos!=null)Minecraft.getInstance().setScreen(new OpticsScreen(0,pos,100));
    }
    static void startMirror(Screen owner,BlockPos pos){
        load();
        if(!approved || cutOff)return;
        var mc=Minecraft.getInstance();
        if(mc.screen!=owner || !mc.isWindowActive())return;
        permissionDialog=new net.minecraft.client.gui.screens.ConfirmScreen(accepted -> {
            permissionDialog=null;
            mc.setScreen(owner);
            if(accepted && approved && !cutOff && mc.isWindowActive()) {
                MirrorFeed.begin(owner,pos,camera,openCv);
            }
        }, Component.literal("Autoriser la webcam locale ?"),
           Component.literal("Aperçu local uniquement, 30 secondes maximum. F8 pour arrêter."));
        mc.setScreen(permissionDialog);
    }
    static void suspendMedia(){
        LocalMedia.cancel();
        MirrorFeed.stop();busy=false;liveAction="";
    }
    static java.util.List<String> letters(){return java.util.List.copyOf(mail);}
    @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e){
        clean();cutOff=false;approved=false;offered=false;allowCamera=false;allowMicrophone=false;allowApi=false;images=false;speech=false;apiKey="";
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.player==null){mail.clear();question="";return;}
        MirrorFeed.tick();RelayMedia.tick();SignalAtmosphere.tick(approved&&!cutOff?visuals:0);
        if(!offered && mc.screen==null && mc.player.tickCount>=12){
            nextPage="";showNotice();
        }
        while(STOP.consumeClick()) emergency();
        while(SETTINGS.consumeClick()) if(mc.screen==null){load();if(approved)mc.setScreen(new RelaySettingsScreen());else{nextPage="settings";showNotice();}}
    }
    @SubscribeEvent public static void screenKey(ScreenEvent.KeyPressed.Pre e) {
        if(STOP.matches(e.getKeyEvent()) && Minecraft.getInstance().player!=null){emergency();e.setCanceled(true);}
    }
    static String value(String key){
        try{return DesktopRelay.allowed(OpenAIService.Outside.valueOf(key))?"Activé":"Coupé";}catch(IllegalArgumentException ignored){}
        return switch(key){
            case "cinema" -> cinema?"Activées":"Passées";
            case "photos" -> photos?"Autorisés":"Coupés";
            case "images" -> images?"Autorisés":"Coupés";
            case "speech" -> speech?"Autorisée":"Coupée";
            case "budget" -> budget+" ¢ US";
            case "network" -> OpenAIService.status();
            case "clue" -> clue;
            case "ledger" -> unlocked?(journal.isBlank()?"Registre 04. Le premier Veilleur était un reflet sans miroir.":journal)+(previousNote.isBlank()?"":"\n"+previousNote):"Sceau fermé. "+clue+" Tape sceau <matériau> dans le terminal.";
            case "cameraRunning" -> MirrorFeed.running()?"on":"off";
            case "mirrorStatus" -> MirrorFeed.status()+(MirrorFeed.running()?" · "+MirrorFeed.remaining()+" s":"");
            case "external" -> MirrorFeed.running()?"Webcam locale · "+MirrorFeed.remaining()+" s":liveAction;
            case "source" -> openCv?"OpenCV":"Windows";
            case "cameraIndex" -> camera<cameraNames.size()?cameraNames.get(camera):"Entrée "+(camera+1);
            case "allowCamera" -> allowCamera?"Autorisée":"Désactivée";
            case "allowMic" -> allowMicrophone?"Autorisée":"Désactivée";
            case "api" -> allowApi?"Autorisé":"Désactivé";
            case "volume" -> volume+" %";
            case "shock" -> shock+" %";
            case "visuals" -> visuals+" %";
            case "voice" -> voiceVolume+" %";
            case "captions" -> captions?"Activés":"Désactivés";
            case "notices" -> notices?"Activées":"Désactivées";
            case "speaker" -> speaker;
            case "mic" -> microphone;
            case "question" -> question;
            case "key" -> apiKey.isEmpty()?"Coller la clé":"Clé en mémoire";
            default -> "";
        };
    }

    static String relayOption(String id){
        switch(id){
            case "network" -> {return OpenAIService.status();}
            case "devices" -> show("settings");
            case "key" -> {
                var pasted=Minecraft.getInstance().keyboardHandler.getClipboard().strip();
                if(pasted.isBlank()||pasted.length()>512||!pasted.chars().allMatch(c->c>=33&&c<=126))return "Clé illisible.";
                apiKey=pasted;OpenAIService.refreshCredentials();return "Clé chargée en mémoire.";
            }
            case "api" -> {relayBusy=false;allowApi=!allowApi;if(!allowApi){OpenAIService.cancel();RelayMedia.release();DesktopRelay.stop();}}
            case "forget" -> {apiKey="";allowApi=false;OpenAIService.cancel();RelayMedia.release();DesktopRelay.stop();return "Clé effacée. Relais coupé.";}
            case "cinema" -> cinema=!cinema;
            case "photos" -> {photos=!photos;if(!photos)CinematicManager.print=null;}
            case "images" -> {images=!images;if(!images){OpenAIService.cancel();RelayMedia.release();}}
            case "speech" -> {speech=!speech;if(!speech){OpenAIService.cancel();Minecraft.getInstance().getSoundManager().stop(RelayMedia.VOICE,null);}}
            case "budget" -> budget=budget<10?10:budget<25?25:budget<50?50:5;
            default -> {try{DesktopRelay.toggle(OpenAIService.Outside.valueOf(id));}catch(IllegalArgumentException ignored){}}
        }
        save();return "";
    }
    private static String nextDevice(boolean input,String current){
        var names=LocalMedia.devices(input);
        return names.get((names.indexOf(current)+1)%names.size());
    }
    private static void option(StationScreen screen,String key){
        switch(key){
            case "source" -> {MirrorFeed.stop();openCv=!openCv;cameraNames=java.util.List.of();camera=0;refreshCameras();}
            case "cameraIndex" -> {camera=(camera+1)%(cameraNames.isEmpty()?8:cameraNames.size());}
            case "allowCamera" -> {
                allowCamera=!allowCamera;
                if(!allowCamera)suspendMedia();else refreshCameras();
            }
            case "allowMic" -> {allowMicrophone=!allowMicrophone;if(!allowMicrophone)suspendMedia();}
            case "api" -> relayOption("api");
            case "volume" -> volume=(volume+25)%125;
            case "shock" -> shock=(shock+25)%125;
            case "visuals" -> visuals=(visuals+25)%125;
            case "voice" -> voiceVolume=(voiceVolume+25)%125;
            case "captions" -> captions=!captions;
            case "notices" -> notices=!notices;
            case "mic" -> microphone=nextDevice(true,microphone);
            case "speaker" -> speaker=nextDevice(false,speaker);
            case "key" -> {
                String pasted=Minecraft.getInstance().keyboardHandler.getClipboard().strip();
                if(!pasted.isEmpty() && pasted.length()<=512 && pasted.chars().allMatch(ch->ch>=33 && ch<=126)){
                    apiKey=pasted;OpenAIService.refreshCredentials();screen.message("Clé chargée pour la session.");
                }else screen.message("Clé illisible.");
            }
            default -> {return;}
        }
        save();
    }
    static void act(StationScreen screen,String action,String text){
        var mc=Minecraft.getInstance();
        if(mc.screen!=screen || mc.player==null)return;
        switch(action){
            case "leave" -> {suspendMedia();return;}
            case "decline" -> {approved=false;nextPage="";requestedMirror=null;emergency();return;}
            case "accept" -> {
                approved=true;cutOff=false;
                boolean start=pendingStart;pendingStart=false;
                String next=nextPage;nextPage="";
                if(requestedMirror!=null)openPhysicalMirror();
                else if(next.equals("settings"))mc.setScreen(new RelaySettingsScreen());
                else if(!next.isEmpty())show(next);
                else mc.setScreen(null);
                if(start)command("accept");
                return;
            }
            case "exit" -> {mc.setScreen(null);return;}
        }
        if(action.equals("keySound")){
            var sound=BuiltInRegistries.SOUND_EVENT.getValue(soundId(Cue.KEY));
            if(volume>0 && sound!=null)mc.getSoundManager().play(SimpleSoundInstance.forUI(sound,1.04f,volume*.004f));
            return;
        }
        if(!approved)return;
        switch(action){
            case "option" -> option(screen,text);
            case "regie" -> mc.setScreen(new RelaySettingsScreen());
            case "solve" -> trySeal(screen,text);
            case "forget" -> screen.message(relayOption("forget"));
            case "test" -> {mc.setScreen(null);command(text);}
            case "stop" -> emergency();
            case "status" -> command("status");
            case "camera" -> {if(MirrorFeed.running())MirrorFeed.stop();else startMirror(screen,null);}
            case "hands","seal" -> {mc.setScreen(null);command(action.equals("hands")?"hands":"mask");}
            case "answer" -> {if(!text.isBlank()){mc.setScreen(null);command("answer "+text.strip());}}
            case "gestureCamera" -> {
                if(!allowCamera||busy)return;
                busy=true;liveAction="Caméra active · geste local";
                LocalMedia.run("gesture",camera,"",0,speaker,result->{
                    busy=false;liveAction="";
                    if(mc.screen!=screen)return;
                    if(result.equals("hands")){mc.setScreen(null);command("hands");}
                    else screen.message("Caméra fermée. Le clavier reste disponible.");
                });
            }
            case "dictate" -> {
                if(!allowMicrophone||busy)return;
                busy=true;liveAction="Micro actif · dictée locale";
                LocalMedia.run("listen",0,"",0,microphone,result->{
                    busy=false;liveAction="";
                    if(mc.screen==screen){
                        if(result.isBlank())screen.message("Micro fermé. Aucune phrase reconnue.");
                        else screen.input("question",result);
                    }
                });
            }
            case "speak" -> {
                if(!busy)LocalMedia.run("speak",0,question,voiceVolume,speaker,r->{});
            }
            case "sendAI" -> {
                if(!allowApi||relayBusy||text.isBlank())return;
                String key=apiKey.isEmpty()?System.getenv("OPENAI_API_KEY"):apiKey;
                if(key==null||key.isBlank()){screen.message("Ajoute une clé dans les préférences OpenAI.");return;}
                relayBusy=true;liveAction="OpenAI actif · texte";
                // Only a game motif recognised on this client may leave it.
                String motif=switch(text.strip().toLowerCase(Locale.ROOT)){
                    case "rouge","verre" -> "CREAK";case "écho","oui" -> "WHISPER";case "non" -> "SILENCE";default -> "WATCH";};
                OpenAIService.direct(key,budget,"SHELTER WALK "+motif+" 1",scene->{
                    relayBusy=false;liveAction="";
                    if(mc.screen!=screen||mc.player==null)return;
                    mc.setScreen(null);
                    if(scene!=null && online())archive(scene.line());
                    command("answer "+text.strip());
                });
            }
            case "import" -> {
                try{
                    String raw=text.strip();
                    if(raw.startsWith("\"") && raw.endsWith("\"") && raw.length()>1)raw=raw.substring(1,raw.length()-1);
                    Path p=Path.of(raw);
                    if(!p.isAbsolute()||raw.startsWith("\\\\")||raw.startsWith("//")){
                        screen.message("Saisis le chemin complet d’une image locale.");return;
                    }
                    MaskTexture.importImage(p,result->{if(mc.screen==screen)screen.message(result);});
                }catch(InvalidPathException ex){screen.message("Chemin illisible.");}
            }
        }
    }
}
