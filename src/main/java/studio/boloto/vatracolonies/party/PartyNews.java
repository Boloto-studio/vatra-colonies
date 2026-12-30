package studio.boloto.vatracolonies.party;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** What a player is told about parties. */
public final class PartyNews {
    public record Member(UUID id, String name, boolean online) {}

    /** Somebody else on the server. @param near close enough to be seen; how far others are stays their secret */
    public record Other(UUID id, String name, boolean near, boolean taken, boolean invited) {}

    public record Goal(String text, int have, int need) {}

    /** A quest that several members do at once. @param by who started it, or empty */
    public record Quest(int id, String title, String by, List<Goal> goals) {}

    /** @param own quests of this player that nobody else in the party has */
    public record State(UUID leader, List<Member> members, List<Quest> together, List<Quest> own, List<Other> others) {}

    public record Health(UUID id, float health, float mana, ResourceLocation world, double x, double y, double z) {}

    public record Healths(List<Health> list) {}

    /** An invitation. @param ticks for how long it can be answered; 0 takes it back */
    public record Call(UUID from, String name, List<String> others, int ticks) {}

    /** A member started a quest that gives away earlier ones this player hasn't done. */
    public record Spoiler(int quest, String by, String title, String line, int missing) {}

    /** What a player does. @param what see {@link Parties#act} */
    public record Act(String what, UUID who, int quest) {}

    static final UUID NOBODY = new UUID(0, 0);

    private PartyNews() {}

    public static void write(State m, FriendlyByteBuf buf) {
        buf.writeUUID(m.leader);
        buf.writeCollection(m.members, (b, e) -> b.writeUUID(e.id).writeUtf(e.name).writeBoolean(e.online));
        buf.writeCollection(m.together, PartyNews::quest);
        buf.writeCollection(m.own, PartyNews::quest);
        buf.writeCollection(m.others, (b, e) -> b.writeUUID(e.id).writeUtf(e.name).writeBoolean(e.near).writeBoolean(e.taken).writeBoolean(e.invited));
    }

    public static State state(FriendlyByteBuf buf) {
        return new State(buf.readUUID(), buf.readList(b -> new Member(b.readUUID(), b.readUtf(), b.readBoolean())), buf.readList(PartyNews::quest), buf.readList(PartyNews::quest),
                buf.readList(b -> new Other(b.readUUID(), b.readUtf(), b.readBoolean(), b.readBoolean(), b.readBoolean())));
    }

    private static void quest(FriendlyByteBuf buf, Quest q) {
        buf.writeVarInt(q.id);
        buf.writeUtf(q.title);
        buf.writeUtf(q.by);
        buf.writeCollection(q.goals, (b, g) -> b.writeUtf(g.text).writeVarInt(g.have).writeVarInt(g.need));
    }

    private static Quest quest(FriendlyByteBuf buf) {
        return new Quest(buf.readVarInt(), buf.readUtf(), buf.readUtf(), buf.readList(b -> new Goal(b.readUtf(), b.readVarInt(), b.readVarInt())));
    }

    public static void write(Healths m, FriendlyByteBuf buf) {
        buf.writeCollection(m.list, (b, e) -> {
            b.writeUUID(e.id);
            b.writeFloat(e.health);
            b.writeFloat(e.mana);
            b.writeResourceLocation(e.world);
            b.writeDouble(e.x);
            b.writeDouble(e.y);
            b.writeDouble(e.z);
        });
    }

    public static Healths healths(FriendlyByteBuf buf) {
        return new Healths(buf.readList(b -> new Health(b.readUUID(), b.readFloat(), b.readFloat(), b.readResourceLocation(), b.readDouble(), b.readDouble(), b.readDouble())));
    }

    public static void write(Call m, FriendlyByteBuf buf) {
        buf.writeUUID(m.from).writeUtf(m.name);
        buf.writeCollection(m.others, FriendlyByteBuf::writeUtf);
        buf.writeVarInt(m.ticks);
    }

    public static Call call(FriendlyByteBuf buf) {
        return new Call(buf.readUUID(), buf.readUtf(), buf.readList(FriendlyByteBuf::readUtf), buf.readVarInt());
    }

    public static void write(Spoiler m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.quest).writeUtf(m.by).writeUtf(m.title).writeUtf(m.line).writeVarInt(m.missing);
    }

    public static Spoiler spoiler(FriendlyByteBuf buf) {
        return new Spoiler(buf.readVarInt(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readVarInt());
    }

    public static void write(Act m, FriendlyByteBuf buf) {
        buf.writeUtf(m.what, 16).writeUUID(m.who).writeVarInt(m.quest);
    }

    public static Act act(FriendlyByteBuf buf) {
        return new Act(buf.readUtf(16), buf.readUUID(), buf.readVarInt());
    }
}
