package studio.boloto.vatracolonies.menus;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.puffish.skillsmod.client.SkillsClientMod;
import net.puffish.skillsmod.client.data.ClientCategoryData;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.skills.Skills;

/** How far the player is on each of the five paths. */
final class Paths {
    /** @param share of the way to the next level, from 0 to 1 */
    record Path(ResourceLocation id, Component name, int level, float share, int points) {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<ResourceLocation> ORDER = List.of(Skills.HUTSUL, Skills.KOZAK, Skills.PLASTUN, Skills.MOLFAR, Skills.MAISTER);
    private static boolean complained;

    private Paths() {}

    /** @return nothing without the skill mod, or before the server sent the trees */
    static List<Path> all() {
        if (!OtherMods.has("puffish_skills")) return List.of();
        try {
            return Reader.read();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!complained) LOG.error("Could not read the paths for the pause menu", e);
            complained = true;
            return List.of();
        }
    }

    private static final class Reader { // only loaded when the skill mod is there
        static List<Path> read() throws ReflectiveOperationException {
            var field = SkillsClientMod.class.getDeclaredField("categories");
            field.setAccessible(true);
            Map<?, ?> trees = (Map<?, ?>) field.get(SkillsClientMod.getInstance());
            List<Path> out = new ArrayList<>();
            for (ResourceLocation id : ORDER) {
                if (!(trees.get(id) instanceof ClientCategoryData tree)) continue;
                boolean levels = tree.hasExperience();
                out.add(new Path(id, tree.getConfig().title(), levels ? tree.getCurrentLevel() : 0, levels ? Math.max(0, Math.min(1, tree.getExperienceProgress())) : 0, tree.getPointsLeft()));
            }
            return out;
        }
    }
}
