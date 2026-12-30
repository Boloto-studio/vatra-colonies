package studio.boloto.vatracolonies.party;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.menus.PartySpoiler;

/** What this player knows about the party. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class ClientParty {
    private static final PartyNews.State NONE = new PartyNews.State(PartyNews.NOBODY, List.of(), List.of(), List.of(), List.of());

    /** An invitation on the screen. Times in milliseconds. */
    public record Card(PartyNews.Call call, long since, long until) {}

    private static PartyNews.State state = NONE;
    private static final Map<UUID, PartyNews.Health> HEALTH = new HashMap<>();
    private static final List<Card> CARDS = new ArrayList<>();
    private static final List<PartyNews.Spoiler> SPOILERS = new ArrayList<>();

    private ClientParty() {}

    public static PartyNews.State state() {
        return state;
    }

    public static boolean leads() {
        return state.leader().equals(me());
    }

    public static UUID me() {
        return Minecraft.getInstance().player == null ? PartyNews.NOBODY : Minecraft.getInstance().player.getUUID();
    }

    @Nullable
    public static PartyNews.Health health(UUID member) {
        return HEALTH.get(member);
    }

    /** How far the whole party is with a goal of a quest it does together, or null. */
    @Nullable
    public static PartyNews.Goal goal(int quest, int goal) {
        for (PartyNews.Quest each : state.together()) if (each.id() == quest) return goal < each.goals().size() ? each.goals().get(goal) : null;
        return null;
    }

    /** Where the other members are. */
    public static List<PartyNews.Health> places() {
        return HEALTH.values().stream().filter(h -> !h.id().equals(me())).toList();
    }

    /** The invitation to answer, or null. */
    @Nullable
    public static Card card() {
        long now = Util.getMillis();
        CARDS.removeIf(c -> now > c.until);
        return CARDS.isEmpty() ? null : CARDS.get(0);
    }

    public static void received(PartyNews.State news) {
        state = news;
        HEALTH.keySet().removeIf(id -> news.members().stream().noneMatch(m -> m.id().equals(id) && m.online()));
    }

    public static void received(PartyNews.Healths news) {
        for (PartyNews.Health each : news.list()) HEALTH.put(each.id(), each);
    }

    public static void received(PartyNews.Call news) {
        CARDS.removeIf(c -> c.call.from().equals(news.from()));
        if (news.ticks() > 0) CARDS.add(new Card(news, Util.getMillis(), Util.getMillis() + news.ticks() * 50L));
    }

    public static void received(PartyNews.Spoiler news) {
        SPOILERS.add(news);
    }

    public static void act(String what, UUID who) {
        Network.sendToServer(new PartyNews.Act(what, who, -1));
    }

    public static void act(String what, int quest) {
        Network.sendToServer(new PartyNews.Act(what, PartyNews.NOBODY, quest));
    }

    public static void answer(Card card, boolean join) {
        CARDS.remove(card);
        if (join) CARDS.clear();
        act(join ? "join" : "refuse", card.call.from());
    }

    public static void look() {
        act("look", PartyNews.NOBODY);
    }

    /** Y and N only while there is something to answer; then they don't do what else they are for. */
    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft game = Minecraft.getInstance();
        if (event.getAction() != GLFW.GLFW_PRESS || game.screen != null || game.player == null || event.getKey() != GLFW.GLFW_KEY_Y && event.getKey() != GLFW.GLFW_KEY_N) return;
        Card card = card();
        if (card == null) return;
        answer(card, event.getKey() == GLFW.GLFW_KEY_Y);
        for (KeyMapping key : game.options.keyMappings) if (key.getKey().getValue() == event.getKey()) while (key.consumeClick()) key.setDown(false);
    }

    /** The question about a quest waits until no other window is open. */
    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft game = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && !SPOILERS.isEmpty() && game.screen == null && game.player != null) game.setScreen(new PartySpoiler(SPOILERS.remove(0)));
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        state = NONE;
        HEALTH.clear();
        CARDS.clear();
        SPOILERS.clear();
    }
}
