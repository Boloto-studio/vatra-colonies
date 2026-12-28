package studio.boloto.vatracolonies.story;

import com.google.gson.Gson;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * How a world's Custom NPCs quests belong together: lines hold quests, quests hold objectives, objectives hold tasks. What Custom NPCs calls a
 * quest is one objective here, or a part of one when its tasks are of different kinds. The Story tab of the workshop writes it into the
 * world as customnpcs/storylines.json; without that file every folder of quests counts as one quest.
 */
public record Storylines(List<Line> lines) {
    public record Line(String id, String name, boolean main, List<Quest> quests) {}

    public record Quest(String id, String title, String text, List<Objective> objectives) {}

    /**
     * @param auto  starts by itself as soon as one of {@code after} is finished; otherwise a dialog or the world has to start it
     * @param after ids of the objectives that lead to this one
     */
    public record Objective(String id, String title, String text, boolean optional, boolean auto, List<String> after, List<Part> parts) {}

    /** One Custom NPCs quest. @param tasks what its goals are called, in their order; an empty one keeps the mod's own words */
    public record Part(int quest, List<String> tasks) {}

    public static final Storylines NONE = new Storylines(List.of());

    /** On a player's side: what the server sent. */
    private static volatile Storylines known = NONE;

    public static Storylines known() {
        return known;
    }

    public static void received(String json) {
        Storylines read = json.isEmpty() ? null : read(json);
        known = read == null ? NONE : read;
    }

    /** @return null if the text makes no sense */
    @Nullable
    public static Storylines read(String json) {
        try {
            Storylines read = new Gson().fromJson(json, Storylines.class);
            for (Line line : read.lines) for (Quest quest : line.quests) for (Objective objective : quest.objectives) {
                if (line.name == null || quest.title == null || quest.text == null || objective.id == null || objective.title == null || objective.text == null || objective.after == null) return null;
                for (Part part : objective.parts) if (part.tasks == null) return null;
            }
            return read;
        } catch (RuntimeException e) { // also missing pieces
            return null;
        }
    }
}
