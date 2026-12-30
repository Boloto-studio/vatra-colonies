package studio.boloto.vatracolonies.tavern;

import circuitlord.reactivemusic.PlayerThread;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The guests' songs: every OGG file in any resource pack's assets/vatra/sounds/tavern, one after the other in an order that is the same for all
 * players. Without files nobody sings. Heard up to 40 blocks away, and the background music steps back meanwhile.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class TavernSongs {
    private static final double FULL = 8, FARTHEST = 40;
    private static final int PAUSE = 60;

    private static BlockPos from;
    private static long order;
    private static int stillSinging, pause, next;
    private static Voice voice;

    private TavernSongs() {}

    public static void received(Evenings.Song song) {
        if (from != null && stillSinging > 0 && !from.closerThan(song.from(), 24) && !nearer(song.from())) return; // two taverns: the nearer one
        if (order != song.order()) {
            next = 0;
            if (voice != null) voice.fading = true;
        }
        order = song.order();
        from = song.from();
        stillSinging = 160;
    }

    private static boolean nearer(BlockPos other) {
        var player = Minecraft.getInstance().player;
        return player != null && other.distSqr(player.blockPosition()) < from.distSqr(player.blockPosition());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft game = Minecraft.getInstance();
        if (game.level == null) {
            from = null;
            voice = null;
            stillSinging = 0;
            return;
        }
        if (game.isPaused()) return;
        if (stillSinging > 0) stillSinging--;
        if (voice != null) {
            if (stillSinging == 0) voice.fading = true;
            if (!game.getSoundManager().isActive(voice) && voice.age > 20) {
                voice = null;
                pause = PAUSE;
            } else if (voice.near() > 0 && ModList.get().isLoaded("reactivemusic")) Background.stepBack(voice.near());
        } else if (stillSinging > 0 && --pause <= 0) {
            List<ResourceLocation> songs = songs(game);
            pause = PAUSE;
            if (songs.isEmpty() || distance() > FARTHEST) return;
            voice = new Voice(songs.get(next++ % songs.size()));
            game.getSoundManager().play(voice);
        }
    }

    private static List<ResourceLocation> songs(Minecraft game) {
        List<ResourceLocation> songs = new ArrayList<>();
        for (ResourceLocation file : game.getResourceManager().listResources("sounds/tavern", f -> f.getNamespace().equals("vatra") && f.getPath().endsWith(".ogg")).keySet())
            songs.add(new ResourceLocation("vatra", file.getPath().substring("sounds/".length(), file.getPath().length() - ".ogg".length())));
        Collections.sort(songs);
        Collections.shuffle(songs, new Random(order));
        return songs;
    }

    private static double distance() {
        var player = Minecraft.getInstance().player;
        return player == null || from == null ? Double.MAX_VALUE : Math.sqrt(player.distanceToSqr(from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5));
    }

    /** Reactive Music's own "quieter while paused" is lowered a little further every tick. */
    private static final class Background {
        static void stepBack(float near) {
            PlayerThread.quietPercentage = Math.min(PlayerThread.quietPercentage, Mth.lerp(near, 1F, 0.25F));
        }
    }

    /** One song. The volume follows the distance by hand, because stereo recordings have none of their own. */
    private static final class Voice extends AbstractTickableSoundInstance {
        private final ResourceLocation file;
        boolean fading;
        int age;
        private float fade = 1;

        Voice(ResourceLocation file) {
            super(SoundEvent.createVariableRangeEvent(file), SoundSource.RECORDS, RandomSource.create());
            this.file = file;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = true;
            this.volume = Math.max(0.01F, near());
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager manager) {
            sound = new Sound(file.toString(), ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, 16);
            WeighedSoundEvents one = new WeighedSoundEvents(file, null);
            one.addSound(sound);
            return one;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        float near() {
            return (float) Mth.clamp(1 - (distance() - FULL) / (FARTHEST - FULL), 0, 1);
        }

        @Override
        public void tick() {
            age++;
            if (fading) fade -= 0.02F;
            volume = Math.max(0, near() * fade);
            if (fade <= 0) stop();
        }
    }
}
