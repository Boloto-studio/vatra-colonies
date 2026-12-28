package studio.boloto.vatracolonies.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;
import net.puffish.skillsmod.api.SkillsAPI;

/**
 * The skill trees themselves are data files in the pack (global_packs/required_data/vatra_skills). A skill that needs
 * code gives the player a tag, and the classes here check that tag. Machines and citizens never have it.
 */
public final class Skills {
    public static final String SEED_POUCH = "vatra.skill.seed_pouch";
    public static final String DOUBLE_WOOD = "vatra.skill.double_wood";
    public static final String GREEN_THUMB = "vatra.skill.green_thumb";
    public static final String GOOD_HARVEST = "vatra.skill.good_harvest";
    public static final String COAL_SACK = "vatra.skill.coal_sack";
    public static final String PATIENT_ANGLER = "vatra.skill.patient_angler";
    public static final String TOOLS_FOR_LIFE = "vatra.skill.tools_for_life";
    public static final String CHILD_OF_THE_CARPATHIANS = "vatra.skill.child_of_the_carpathians";

    public static final ResourceLocation HUTSUL = new ResourceLocation("vatra", "hutsul");
    public static final ResourceLocation KOZAK = new ResourceLocation("vatra", "kozak");

    public static final ResourceLocation PLASTUN = new ResourceLocation("vatra", "plastun");

    public static final ResourceLocation MOLFAR = new ResourceLocation("vatra", "molfar");

    public static final ResourceLocation MAISTER = new ResourceLocation("vatra", "maister");

    public static String maister(String skill) {
        return "vatra.skill.maister." + skill;
    }

    public static String molfar(String skill) {
        return "vatra.skill.molfar." + skill;
    }

    public static String plastun(String skill) {
        return "vatra.skill.plastun." + skill;
    }

    public static String kozak(String skill) {
        return "vatra.skill.kozak." + skill;
    }

    private Skills() {}

    public static boolean has(Entity entity, String skill) {
        return entity instanceof ServerPlayer && !(entity instanceof FakePlayer) && entity.getTags().contains(skill);
    }

    public static void addExperience(ServerPlayer player, ResourceLocation tree, int amount) {
        if (amount > 0 && !(player instanceof FakePlayer) && !player.isCreative() && ModList.get().isLoaded("puffish_skills")) {
            Api.add(player, tree, amount);
        }
    }

    /** Whether the player learned every skill in a tree. */
    static boolean finished(ServerPlayer player, ResourceLocation tree) {
        return !(player instanceof FakePlayer) && ModList.get().isLoaded("puffish_skills") && Api.finished(player, tree);
    }

    private static final class Api { // only loaded when the skill mod is there
        static void add(ServerPlayer player, ResourceLocation tree, int amount) {
            SkillsAPI.getCategory(tree).flatMap(c -> c.getExperience()).ifPresent(e -> e.addTotal(player, amount));
        }

        static boolean finished(ServerPlayer player, ResourceLocation tree) {
            return SkillsAPI.getCategory(tree).map(c -> {
                long all = c.streamSkills().count();
                return all > 0 && c.streamUnlockedSkills(player).count() >= all;
            }).orElse(false);
        }
    }
}
