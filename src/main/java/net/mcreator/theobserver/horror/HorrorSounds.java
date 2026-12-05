package net.mcreator.theobserver.horror;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class HorrorSounds {

    private HorrorSounds() {}

    public enum Cue {
        PICKUP, HANGUP, STATIC_LOW, STATIC_HIGH,
        DISTANT_KNOCK, NEAR_KNOCK, WOOD_CREAK,
        METAL_CREAK, GLASS_TAP, GLASS_CRACK,
        FOOTSTEP_FAR, FOOTSTEP_NEAR, WHISPER,
        BREATH, HEARTBEAT, TENSION, REVEAL,
        VANISH, CHASE, JUMPSCARE, JUMPSCARE_ECHO, NOTIFICATION, DISTORTION, CINEMATIC, TRANSITION, FINALE, KEY
    }

    public static void play(ServerLevel level, BlockPos pos, Cue cue) {

        String name = "horror_" + cue.name().toLowerCase(java.util.Locale.ROOT);

        Identifier id = Identifier.fromNamespaceAndPath(
            "the_observer", name
        );

        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.getValue(id);

        if (sound == null) {
            System.err.println(
                "[TheObserver] Son non enregistre : " + id
            );
            return;
        }

        float volume = cue == Cue.JUMPSCARE ? 0.85f
                     : cue == Cue.TENSION ? 0.45f
                     : 0.75f;

        level.playSound(
            null, pos, sound,
            SoundSource.HOSTILE, volume, 1.0f
        );
    }
}
