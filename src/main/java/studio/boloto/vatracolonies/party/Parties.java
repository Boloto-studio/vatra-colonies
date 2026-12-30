package studio.boloto.vatracolonies.party;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;

/** All parties of a world. The server decides everything; players only ask, see {@link #act}. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class Parties extends SavedData {
    /** How long an invitation waits, and how long somebody who left the game keeps the place, in ticks. */
    private static final int WAIT = 20 * 60, AWAY = 20 * 60 * 30, NEAR = 64;

    private record Invitation(UUID from, UUID to, int until) {}

    private final Map<UUID, Party> parties = new HashMap<>();
    /** Not saved: after a restart nobody waits any more, and everybody gets the full time to come back. */
    private static final List<Invitation> INVITED = new ArrayList<>();
    private static final Map<UUID, Integer> GONE = new HashMap<>();

    static Parties of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Parties::load, Parties::new, VatraColonies.MOD_ID + "_parties");
    }

    private static Parties load(CompoundTag tag) {
        Parties all = new Parties();
        for (Tag each : tag.getList("parties", Tag.TAG_COMPOUND)) {
            Party party = Party.load((CompoundTag) each);
            all.parties.put(party.id, party);
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Party party : parties.values()) list.add(party.save());
        tag.put("parties", list);
        return tag;
    }

    @Nullable
    Party of(UUID player) {
        for (Party party : parties.values()) if (party.members.containsKey(player)) return party;
        return null;
    }

    static List<ServerPlayer> online(MinecraftServer server, Party party) {
        List<ServerPlayer> here = new ArrayList<>();
        for (UUID member : party.members.keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(member);
            if (player != null) here.add(player);
        }
        return here;
    }

    /** The members who are in the game, the player first; only the player without a party. */
    public static List<ServerPlayer> with(ServerPlayer player) {
        Party party = of(player.server).of(player.getUUID());
        if (party == null) return List.of(player);
        List<ServerPlayer> all = online(player.server, party);
        all.remove(player);
        all.add(0, player);
        return all;
    }

    // ---- what players do

    public static void act(ServerPlayer player, PartyNews.Act act) {
        Parties all = of(player.server);
        Party party = all.of(player.getUUID());
        boolean leads = party != null && party.leader.equals(player.getUUID());
        ServerPlayer other = player.server.getPlayerList().getPlayer(act.who());
        switch (act.what()) {
            case "invite" -> all.invite(player, party, other);
            case "join" -> all.join(player, act.who());
            case "refuse" -> {
                if (INVITED.removeIf(i -> i.to.equals(player.getUUID()) && i.from.equals(act.who())) && other != null) {
                    say(other, "refused", player.getScoreboardName());
                    all.tell(other);
                }
            }
            case "remove" -> {
                if (!leads || act.who().equals(player.getUUID()) || !party.members.containsKey(act.who())) return;
                all.out(player.server, party, act.who(), "removed");
            }
            case "leave" -> {
                if (party != null) all.out(player.server, party, player.getUUID(), "left");
            }
            case "disband" -> {
                if (leads) all.end(player.server, party, "disbanded");
            }
            case "look" -> all.tell(player);
            case "share", "help", "skip" -> {
                if (party != null && ModList.get().isLoaded("customnpcs")) PartyQuests.act(player, party, act.what(), act.quest());
                all.setDirty();
            }
            default -> {}
        }
    }

    private void invite(ServerPlayer player, @Nullable Party party, @Nullable ServerPlayer other) {
        if (other == null || other == player || party != null && (!party.leader.equals(player.getUUID()) || party.members.size() >= Party.MOST)) return;
        if (of(other.getUUID()) != null || INVITED.stream().anyMatch(i -> i.from.equals(player.getUUID()) && i.to.equals(other.getUUID()))) return;
        INVITED.add(new Invitation(player.getUUID(), other.getUUID(), player.server.getTickCount() + WAIT));
        List<String> names = party == null ? List.of() : party.members.entrySet().stream().filter(e -> !e.getKey().equals(player.getUUID())).map(Map.Entry::getValue).toList();
        Network.sendTo(other, new PartyNews.Call(player.getUUID(), player.getScoreboardName(), names, WAIT));
        tell(player);
    }

    private void join(ServerPlayer player, UUID from) {
        if (!INVITED.removeIf(i -> i.to.equals(player.getUUID()) && i.from.equals(from))) return;
        ServerPlayer leader = player.server.getPlayerList().getPlayer(from);
        Party party = of(from);
        if (of(player.getUUID()) != null) return;
        if (leader == null || party != null && (!party.leader.equals(from) || party.members.size() >= Party.MOST)) {
            say(player, party == null ? "over" : "full");
            return;
        }
        if (party == null) {
            party = new Party(UUID.randomUUID(), from, leader.getScoreboardName());
            parties.put(party.id, party);
        }
        party.members.put(player.getUUID(), player.getScoreboardName());
        INVITED.removeIf(i -> i.to.equals(player.getUUID()) || i.from.equals(player.getUUID()));
        if (party.members.size() >= Party.MOST) takeBack(player.server, from);
        setDirty();
        for (ServerPlayer each : online(player.server, party)) if (each != player) say(each, "joined", player.getScoreboardName());
        say(player, "you_joined", leader.getScoreboardName());
        tell(player.server, party);
    }

    private static void takeBack(MinecraftServer server, UUID from) {
        INVITED.removeIf(i -> {
            if (!i.from.equals(from)) return false;
            ServerPlayer to = server.getPlayerList().getPlayer(i.to);
            if (to != null) Network.sendTo(to, new PartyNews.Call(from, "", List.of(), 0));
            return true;
        });
    }

    /** @param why the end of the message's key */
    private void out(MinecraftServer server, Party party, UUID member, String why) {
        String name = party.members.remove(member);
        ServerPlayer player = server.getPlayerList().getPlayer(member);
        if (ModList.get().isLoaded("customnpcs")) PartyQuests.left(party, member, player);
        party.helping.remove(member);
        party.spoiled.remove(member);
        GONE.remove(member);
        takeBack(server, member);
        setDirty();
        if (player != null) {
            say(player, "you_" + why);
            tell(player);
        }
        for (ServerPlayer each : online(server, party)) say(each, why, name);
        if (party.members.size() < 2) {
            end(server, party, "alone");
            return;
        }
        if (party.leader.equals(member)) {
            List<ServerPlayer> here = online(server, party);
            party.leader = here.isEmpty() ? party.members.keySet().iterator().next() : here.get(0).getUUID();
            for (ServerPlayer each : here) say(each, "leads", party.members.get(party.leader));
        }
        tell(server, party);
    }

    private void end(MinecraftServer server, Party party, String why) {
        List<ServerPlayer> here = online(server, party);
        parties.remove(party.id);
        takeBack(server, party.leader);
        for (UUID member : party.members.keySet()) {
            GONE.remove(member);
            if (ModList.get().isLoaded("customnpcs")) PartyQuests.left(party, member, server.getPlayerList().getPlayer(member));
        }
        setDirty();
        for (ServerPlayer each : here) {
            say(each, why);
            tell(each);
        }
    }

    static void say(ServerPlayer player, String key, Object... with) {
        player.sendSystemMessage(Component.translatable("vatracolonies.party." + key, with));
    }

    // ---- what players are told

    static void tell(MinecraftServer server, Party party) {
        for (ServerPlayer each : online(server, party)) of(server).tell(each);
    }

    private void tell(ServerPlayer player) {
        Party party = of(player.getUUID());
        List<PartyNews.Other> others = new ArrayList<>();
        for (ServerPlayer each : player.server.getPlayerList().getPlayers()) {
            if (each == player || party != null && party.members.containsKey(each.getUUID())) continue;
            others.add(new PartyNews.Other(each.getUUID(), each.getScoreboardName(), each.level() == player.level() && each.distanceToSqr(player) < NEAR * NEAR, of(each.getUUID()) != null,
                    INVITED.stream().anyMatch(i -> i.from.equals(player.getUUID()) && i.to.equals(each.getUUID()))));
        }
        if (party == null) {
            Network.sendTo(player, new PartyNews.State(PartyNews.NOBODY, List.of(), List.of(), List.of(), others));
            return;
        }
        List<PartyNews.Member> members = new ArrayList<>();
        party.members.forEach((id, name) -> members.add(new PartyNews.Member(id, name, player.server.getPlayerList().getPlayer(id) != null)));
        boolean quests = ModList.get().isLoaded("customnpcs");
        Network.sendTo(player, new PartyNews.State(party.leader, members, quests ? PartyQuests.together(player, party) : List.of(), quests ? PartyQuests.own(player, party) : List.of(), others));
    }

    private static PartyNews.Health health(ServerPlayer player) {
        return new PartyNews.Health(player.getUUID(), player.isAlive() ? Mth.clamp(player.getHealth() / player.getMaxHealth(), 0, 1) : 0,
                ModList.get().isLoaded("irons_spellbooks") ? Mana.of(player) : 0, player.level().dimension().location(), player.getX(), player.getY(), player.getZ());
    }

    private void each(Consumer<Party> with) {
        for (Party party : List.copyOf(parties.values())) with.accept(party);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        Parties all = of(server);
        if (now % 20 == 0) INVITED.removeIf(i -> {
            if (now < i.until) return false;
            ServerPlayer from = server.getPlayerList().getPlayer(i.from);
            if (from != null) say(from, "no_answer", all.name(server, i.to));
            return true;
        });
        if (all.parties.isEmpty()) return;
        boolean quests = ModList.get().isLoaded("customnpcs");
        all.each(party -> {
            List<ServerPlayer> here = online(server, party);
            if (quests && here.size() > 1 && PartyQuests.tick(party, here, now)) all.setDirty();
            if (now % 5 == 0 && here.size() > 1) {
                PartyNews.Healths news = new PartyNews.Healths(here.stream().map(Parties::health).toList());
                for (ServerPlayer each : here) Network.sendTo(each, news);
            }
            if (now % 200 == 0) for (UUID member : List.copyOf(party.members.keySet())) {
                if (server.getPlayerList().getPlayer(member) != null) GONE.remove(member);
                else if (now - GONE.computeIfAbsent(member, k -> now) > AWAY && all.parties.containsKey(party.id) && party.members.containsKey(member)) all.out(server, party, member, "away");
            }
        });
    }

    private String name(MinecraftServer server, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player == null ? "?" : player.getScoreboardName();
    }

    /** Members can't hurt each other, whatever they do it with. Their animals can't either. */
    @SubscribeEvent
    public static void onAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer hit)) return;
        net.minecraft.world.entity.Entity by = event.getSource().getEntity();
        if (by instanceof net.minecraft.world.entity.OwnableEntity owned && !(by instanceof net.minecraft.world.entity.player.Player) && owned.getOwner() != null) by = owned.getOwner();
        if (!(by instanceof ServerPlayer from) || from == hit) return;
        Party party = of(hit.server).of(hit.getUUID());
        if (party != null && party.members.containsKey(from.getUUID())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Parties all = of(player.server);
        Party party = all.of(player.getUUID());
        if (party == null) all.tell(player);
        else {
            party.members.put(player.getUUID(), player.getScoreboardName());
            tell(player.server, party);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        takeBack(player.server, player.getUUID());
        INVITED.removeIf(i -> i.to.equals(player.getUUID()));
        Party party = of(player.server).of(player.getUUID());
        // the player is still on the list at this moment
        if (party != null) player.server.tell(new net.minecraft.server.TickTask(player.server.getTickCount() + 1, () -> tell(player.server, party)));
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        INVITED.clear();
        GONE.clear();
        if (ModList.get().isLoaded("customnpcs")) PartyQuests.forget();
    }

    /** Only loaded when Iron's Spells is there. */
    private static final class Mana {
        static float of(ServerPlayer player) {
            double most = player.getAttributeValue(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA.get());
            return most <= 0 ? 0 : (float) Mth.clamp(io.redspace.ironsspellbooks.api.magic.MagicData.getPlayerMagicData(player).getMana() / most, 0, 1);
        }
    }
}
