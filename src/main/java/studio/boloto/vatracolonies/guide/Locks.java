package studio.boloto.vatracolonies.guide;

import java.util.List;
import java.util.Set;

/** What the server said about locked recipes. No client classes in here, because the server loads it too. */
public final class Locks {
    private static volatile Set<String> open = Set.of();
    private static volatile int changes;

    private Locks() {}

    public static void received(List<String> skills) {
        open = Set.copyOf(skills);
        changes++;
    }

    static boolean isOpen(String skill) {
        return open.contains(skill);
    }

    static int changes() {
        return changes;
    }
}
