package studio.boloto.vatracolonies.music;

import com.mojang.blaze3d.audio.OggAudioStream;
import com.mojang.logging.LogUtils;
import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import javax.sound.sampled.AudioFormat;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.player.JavaSoundAudioDevice;
import javazoom.jl.player.advanced.AdvancedPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * Lets Reactive Music play Minecraft's own soundtrack. The songs come from the player's own Minecraft files, because Mojang doesn't allow packs to
 * include them. In the song list they are called "minecraft/game/calm1" and so on, after the files in minecraft:sounds/music.
 * Reactive Music only reads MP3; this reads Minecraft's OGG files and hands the sound to the same player, so fading and volume keep working.
 */
public final class SoundtrackPlayer extends AdvancedPlayer {
    public static final String PREFIX = "minecraft/";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PIECE = 8192;
    /** Decibels added to each song, so that quiet old songs and loud new ones sit at about the same level as Reactive Music's. */
    private static final Map<String, Float> LOUDER = Map.ofEntries(
            Map.entry("game/a_familiar_room", -0.9f),
            Map.entry("game/ancestry", 0.4f),
            Map.entry("game/an_ordinary_day", 0.3f),
            Map.entry("game/bromeliad", -1.4f),
            Map.entry("game/calm1", 5.4f),
            Map.entry("game/calm2", 4.1f),
            Map.entry("game/calm3", 7.8f),
            Map.entry("game/comforting_memories", -1.2f),
            Map.entry("game/creative/creative1", 2.5f),
            Map.entry("game/creative/creative2", -1.8f),
            Map.entry("game/creative/creative3", 0.1f),
            Map.entry("game/creative/creative4", -0.6f),
            Map.entry("game/creative/creative5", 5.1f),
            Map.entry("game/creative/creative6", 5.6f),
            Map.entry("game/crescent_dunes", -2.4f),
            Map.entry("game/echo_in_the_wind", -1.5f),
            Map.entry("game/end/boss", 12f),
            Map.entry("game/end/credits", -1.3f),
            Map.entry("game/end/end", 6.3f),
            Map.entry("game/floating_dream", -1.0f),
            Map.entry("game/hal1", 9.2f),
            Map.entry("game/hal2", 4.6f),
            Map.entry("game/hal3", 9.6f),
            Map.entry("game/hal4", 6.0f),
            Map.entry("game/infinite_amethyst", -1.7f),
            Map.entry("game/left_to_bloom", -0.1f),
            Map.entry("game/nether/crimson_forest/chrysopoeia", -3.0f),
            Map.entry("game/nether/nether1", 5.1f),
            Map.entry("game/nether/nether2", 5.1f),
            Map.entry("game/nether/nether3", 4.8f),
            Map.entry("game/nether/nether4", 5.7f),
            Map.entry("game/nether/nether_wastes/rubedo", 0.8f),
            Map.entry("game/nether/soulsand_valley/so_below", -2.2f),
            Map.entry("game/nuance1", 12f),
            Map.entry("game/nuance2", 12f),
            Map.entry("game/one_more_day", -0.5f),
            Map.entry("game/piano1", 8.5f),
            Map.entry("game/piano2", 3.6f),
            Map.entry("game/piano3", 6.5f),
            Map.entry("game/stand_tall", 1.5f),
            Map.entry("game/swamp/aerie", -0.1f),
            Map.entry("game/swamp/firebugs", -0.6f),
            Map.entry("game/swamp/labyrinthine", -1.4f),
            Map.entry("game/water/axolotl", -2.0f),
            Map.entry("game/water/dragon_fish", -1.2f),
            Map.entry("game/water/shuniji", -0.6f),
            Map.entry("game/wending", -1.9f),
            Map.entry("menu/menu1", 5.0f),
            Map.entry("menu/menu2", 5.8f),
            Map.entry("menu/menu3", 4.3f),
            Map.entry("menu/menu4", 2.4f));

    /** Marks a song that is an OGG file. */
    public static final class Song extends FilterInputStream {
        final String name;

        Song(String name, InputStream file) {
            super(file);
            this.name = name;
        }
    }

    private static final class Speaker extends JavaSoundAudioDevice {
        Speaker(AudioFormat format) {
            setAudioFormat(format);
        }
    }

    private final OggAudioStream ogg;
    private final float louder;

    private SoundtrackPlayer(OggAudioStream ogg, String name) throws JavaLayerException {
        super(silence(), new Speaker(ogg.getFormat()));
        this.ogg = ogg;
        this.louder = (float) Math.pow(10, LOUDER.getOrDefault(name, 0f) / 20);
    }

    /** Never null: a song that can't be found is an empty one, because Reactive Music would keep asking for it without a pause. */
    public static InputStream open(String song) {
        String name = song.substring(PREFIX.length());
        try {
            return new Song(name, Minecraft.getInstance().getResourceManager().open(new ResourceLocation("minecraft", "sounds/music/" + name + ".ogg")));
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Minecraft's song {} can't be played: {}", name, e.toString());
            return silence();
        }
    }

    public static AdvancedPlayer player(InputStream file) throws JavaLayerException {
        if (!(file instanceof Song song)) return new AdvancedPlayer(file);
        try {
            return new SoundtrackPlayer(new OggAudioStream(song), song.name);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Minecraft's song {} can't be read: {}", song.name, e.toString());
            return new AdvancedPlayer(silence());
        }
    }

    private static InputStream silence() {
        return new ByteArrayInputStream(new byte[0]);
    }

    /** One piece of the song; false at its end. An error only ends this song: thrown on, it would stop all music until the game restarts. */
    @Override
    protected boolean decodeFrame() {
        if (queuedToStop) {
            queuedToStop = false;
            return false;
        }
        var out = getAudioDevice();
        if (out == null) return false;
        try {
            ByteBuffer piece = ogg.read(PIECE);
            if (piece == null || piece.remaining() < 2) return false;
            var sound = piece.order(ByteOrder.nativeOrder()).asShortBuffer();
            short[] samples = new short[sound.remaining()];
            for (int i = 0; i < samples.length; i++) samples[i] = (short) Math.max(-32768, Math.min(32767, Math.round(sound.get(i) * louder)));
            out.write(samples, 0, samples.length);
            return true;
        } catch (IOException | JavaLayerException | RuntimeException e) {
            LOGGER.warn("One of Minecraft's songs stopped early: {}", e.toString());
            return false;
        }
    }

    @Override
    public synchronized void close() {
        boolean open = getAudioDevice() != null;
        super.close();
        if (!open) return;
        try {
            ogg.close();
        } catch (IOException e) {
            // nothing left to do
        }
    }
}
