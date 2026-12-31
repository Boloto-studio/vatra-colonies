package studio.boloto.vatracolonies.music;

import circuitlord.reactivemusic.PlayerThread;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Plays battle songs through Reactive Music's own player: the calm song fades out quickly, a battle song starts, and a while after the fight the calm
 * music comes back. The songs are listed in resourcepacks/VatraMusic/battle.json, by kind of battle and by boss. A kind without songs uses "battle".
 */
public final class BattleMusic {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int QUICK = 30, SLOW = 100, BETWEEN = 20, SHORTEST = 200;
    private static final Random RANDOM = new Random();

    private static JsonObject list;
    /** The songs being played now, or none outside a battle. */
    private static List<String> playing = List.of();
    private static String last = "";
    private static float volume = 1;
    private static int silence, age;
    /** Ticks without music after a battle, for Reactive Music. */
    public static int pauseAfter;

    private BattleMusic() {}

    /** Every tick, before Reactive Music. True while it should leave the player alone. */
    public static boolean tick(PlayerThread player, boolean idle) {
        boolean inWorld = Minecraft.getInstance().level != null;
        if (!inWorld) BattleNews.now = BattleWatch.News.PEACE;
        List<String> wanted = songs(BattleNews.now);
        if (playing.isEmpty() && wanted.isEmpty()) {
            if (volume >= 1) return false;
            volume = Math.min(1, volume + 1F / QUICK); // the fight was over before its song began
            gain(player);
            return true;
        }
        age++;
        boolean change = !wanted.equals(playing) && (playing.isEmpty() || wanted.isEmpty() || age > SHORTEST);
        if (change) {
            volume -= 1F / (wanted.isEmpty() && inWorld ? SLOW : QUICK);
            if (volume > 0 && !idle) {
                gain(player);
                return true;
            }
            player.resetPlayer();
            playing = wanted;
            volume = 1;
            age = 0;
            silence = BETWEEN;
            if (playing.isEmpty()) {
                pauseAfter = 200 + RANDOM.nextInt(400);
                return true;
            }
        } else volume = Math.min(1, volume + 1F / QUICK);
        if (idle && ++silence > BETWEEN) {
            silence = 0;
            List<String> choice = new ArrayList<>(playing);
            if (choice.size() > 1) choice.remove(last);
            last = choice.get(RANDOM.nextInt(choice.size()));
            LOGGER.info("Battle music for {}: {}", BattleNews.now, last);
            player.play(last);
        }
        gain(player);
        return true;
    }

    private static void gain(PlayerThread player) {
        player.setGainPercentage(volume);
        player.processRealGain();
    }

    private static List<String> songs(BattleWatch.News news) {
        if (news.kind() == BattleWatch.Kind.NONE) return List.of();
        if (list == null) load();
        List<String> found = List.of();
        if (!news.boss().isEmpty() && list.get("bosses") instanceof JsonObject bosses) found = read(bosses, news.boss());
        if (found.isEmpty()) found = read(list, news.kind().name().toLowerCase(java.util.Locale.ROOT));
        return found.isEmpty() ? read(list, "battle") : found;
    }

    private static List<String> read(JsonObject from, String name) {
        List<String> songs = new ArrayList<>();
        if (from.has(name) && from.get(name).isJsonArray()) from.getAsJsonArray(name).forEach(song -> songs.add(song.getAsString()));
        return songs;
    }

    private static void load() {
        list = new JsonObject();
        Path file = FMLPaths.GAMEDIR.get().resolve("resourcepacks/VatraMusic/battle.json");
        if (!Files.exists(file)) return;
        try (Reader in = Files.newBufferedReader(file)) {
            list = new Gson().fromJson(in, JsonObject.class);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("The battle songs can't be read: {}", e.toString());
        }
        if (list == null) list = new JsonObject();
    }
}
