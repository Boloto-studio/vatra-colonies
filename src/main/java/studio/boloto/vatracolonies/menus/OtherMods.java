package studio.boloto.vatracolonies.menus;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.workerbuildings.ITownHallView;
import com.mojang.logging.LogUtils;
import java.lang.reflect.InvocationTargetException;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.puffish.skillsmod.client.SkillsClientMod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Opens other mods' screens. Every mod is optional: its button is grey without it. Screens that are public are opened directly; the others
 * by counting one press of the mod's own key, which works no matter what key it is on, or if it has none.
 */
final class OtherMods {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> COMPLAINED = new HashSet<>();

    private interface Task {
        void run() throws Throwable;
    }

    private OtherMods() {}

    static boolean has(String mod) {
        return ModList.get().isLoaded(mod);
    }

    /** @return whether it worked; if not, that is logged once for each thing */
    private static boolean attempt(String what, Task task) {
        try {
            task.run();
            return true;
        } catch (Throwable e) {
            if (e instanceof VirtualMachineError error) throw error;
            if (COMPLAINED.add(what)) LOG.error("Could not open {}", what, e instanceof InvocationTargetException called ? called.getCause() : e);
            return false;
        }
    }

    // ---- keys

    @Nullable
    static KeyMapping key(String id) {
        for (KeyMapping key : Minecraft.getInstance().options.keyMappings) if (key.getName().equals(id)) return key;
        return null;
    }

    /** A name with its key behind it, if it has one. */
    static Component withKey(Component name, String id) {
        KeyMapping key = key(id);
        if (key == null || key.isUnbound()) return name;
        return name.copy().append(Component.literal(" (").append(key.getTranslatedKeyMessage()).append(")").withStyle(s -> s.withColor(Art.SAND & 0xFFFFFF)));
    }

    /** Closes the menu and lets the mod think its key was pressed once. The mods look at that on the next tick. */
    static boolean press(String id) {
        return attempt(id, () -> {
            KeyMapping key = key(id);
            if (key == null) throw new IllegalStateException("There is no key called " + id);
            Minecraft.getInstance().setScreen(null);
            Integer count = ObfuscationReflectionHelper.getPrivateValue(KeyMapping.class, key, "f_90818_"); // clickCount
            ObfuscationReflectionHelper.setPrivateValue(KeyMapping.class, key, count == null ? 1 : count + 1, "f_90818_");
        });
    }

    // ---- quests

    private static final String QUESTS = "dev.ftb.mods.ftbquests.client.ClientQuestFile";

    static boolean quests() {
        return attempt("the quest book", () -> Class.forName(QUESTS).getMethod("openGui").invoke(null));
    }

    /** How many quests have a reward waiting. */
    static int questRewards(Player player) {
        int[] count = {0};
        if (has("ftbquests")) attempt("the number of finished quests", () -> {
            Class<?> type = Class.forName(QUESTS);
            if (!(boolean) type.getMethod("exists").invoke(null)) return;
            Object file = type.getField("INSTANCE").get(null), team = type.getField("selfTeamData").get(file);
            if (team == null) return;
            var waiting = team.getClass().getMethod("hasUnclaimedRewards", UUID.class, Class.forName("dev.ftb.mods.ftbquests.quest.QuestObject"));
            Consumer<Object> look = quest -> {
                try {
                    if ((boolean) waiting.invoke(team, player.getUUID(), quest)) count[0]++;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            };
            type.getMethod("forAllQuests", Consumer.class).invoke(file, look);
        });
        return count[0];
    }

    // ---- the rest

    /** @return false if the player has no city, or it has no town hall yet */
    static boolean city(Player player) {
        boolean[] opened = {false};
        attempt("the city", () -> {
            ITownHallView hall = City.hall(player);
            if (hall == null) return;
            hall.openGui(false);
            opened[0] = true;
        });
        return opened[0];
    }

    private static final class City { // only loaded when MineColonies is there
        @Nullable
        static ITownHallView hall(Player player) {
            IColony colony = IColonyManager.getInstance().getIColonyByOwner(player.level(), player);
            if (colony == null) { // a member of someone else's city
                IColonyView near = IColonyManager.getInstance().getClosestColonyView(player.level(), player.blockPosition());
                if (near != null && near.getPermissions().isColonyMember(player)) colony = near;
            }
            return colony instanceof IColonyView view && view.hasTownHall() ? view.getTownHall() : null;
        }
    }

    static boolean factions(Player player) {
        return attempt("the factions", () -> open((Screen) Class.forName("com.talhanation.recruits.client.gui.faction.TeamMainScreen")
                .getConstructor(Player.class).newInstance(player)));
    }

    static boolean bestiary() {
        return attempt("the bestiary", () -> {
            ItemStack book = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("alexsmobs", "animal_dictionary")));
            open((Screen) Class.forName("com.github.alexthe666.alexsmobs.client.gui.GUIAnimalDictionary").getConstructor(ItemStack.class).newInstance(book));
        });
    }

    /** @param tree which tree to show first, or null for the last one */
    static boolean skills(@Nullable ResourceLocation tree) {
        return attempt("the skill trees", () -> Skills.open(tree));
    }

    private static final class Skills {
        static void open(@Nullable ResourceLocation tree) {
            SkillsClientMod.getInstance().openScreen(Optional.ofNullable(tree));
        }
    }

    private static void open(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }
}
