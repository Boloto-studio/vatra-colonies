package studio.boloto.vatracolonies.party;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** A few players who play together for a while. */
final class Party {
    static final int MOST = 5;

    final UUID id;
    UUID leader;
    /** In the order they came, with their names. */
    final Map<UUID, String> members = new LinkedHashMap<>();
    /** Quests that a member only helps with: they don't count for that player's own story. */
    final Map<UUID, Set<Integer>> helping = new HashMap<>();
    /** Lines of the story whose later quests a member agreed to see. */
    final Map<UUID, Set<String>> spoiled = new HashMap<>();

    Party(UUID id, UUID leader, String name) {
        this.id = id;
        this.leader = leader;
        members.put(leader, name);
    }

    boolean helps(UUID member, int quest) {
        return helping.getOrDefault(member, Set.of()).contains(quest);
    }

    void help(UUID member, int quest) {
        helping.computeIfAbsent(member, k -> new HashSet<>()).add(quest);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", id);
        tag.putUUID("leader", leader);
        ListTag list = new ListTag();
        members.forEach((member, name) -> {
            CompoundTag each = new CompoundTag();
            each.putUUID("id", member);
            each.putString("name", name);
            each.putIntArray("helping", helping.getOrDefault(member, Set.of()).stream().mapToInt(k -> k).toArray());
            ListTag lines = new ListTag();
            for (String line : spoiled.getOrDefault(member, Set.of())) lines.add(net.minecraft.nbt.StringTag.valueOf(line));
            each.put("spoiled", lines);
            list.add(each);
        });
        tag.put("members", list);
        return tag;
    }

    static Party load(CompoundTag tag) {
        Party party = new Party(tag.getUUID("id"), tag.getUUID("leader"), "");
        party.members.clear();
        for (Tag each : tag.getList("members", Tag.TAG_COMPOUND)) {
            CompoundTag member = (CompoundTag) each;
            UUID id = member.getUUID("id");
            party.members.put(id, member.getString("name"));
            for (int quest : member.getIntArray("helping")) party.help(id, quest);
            for (Tag line : member.getList("spoiled", Tag.TAG_STRING)) party.spoiled.computeIfAbsent(id, k -> new HashSet<>()).add(line.getAsString());
        }
        return party;
    }
}
