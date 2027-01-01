package studio.boloto.vatracolonies.deck;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** Which button does what. An action is the name of one of the game's key settings, or one of our own that start with "deck.". */
public final class Bindings {
    public static final String NONE = "deck.none", QUICK = "deck.quick", PAUSE = "deck.pause", NEXT = "deck.next", BACK = "deck.back", ROLL = "deck.roll";
    private static final String BOOST = "key.vatracolonies.mount_boost";

    /** On foot, on a land animal or a boat, and in the air or under water on one of Ice and Fire's creatures. The last two only say what is different. */
    public enum When {FOOT, RIDE, FLY}

    private static final Map<When, Map<PadButton, String>> usual = new EnumMap<>(When.class), set = new EnumMap<>(When.class);

    static {
        for (When when : When.values()) usual.put(when, new EnumMap<>(PadButton.class));
        put(When.FOOT, PadButton.A, "key.jump", PadButton.B, ROLL, PadButton.X, "key.epicfight.switch_mode", PadButton.Y, "key.inventory",
                PadButton.L1, BACK, PadButton.R1, NEXT, PadButton.L2, "key.use", PadButton.R2, "key.attack", PadButton.L3, "key.sprint", PadButton.R3, "key.epicfight.lock_on",
                PadButton.UP, "key.togglePerspective", PadButton.DOWN, "key.drop", PadButton.LEFT, "key.swapOffhand", PadButton.RIGHT, "key.kindred.summon_active_pet",
                PadButton.VIEW, "gui.xaero_open_map", PadButton.MENU, PAUSE, PadButton.L4, QUICK, PadButton.L5, "key.sneak",
                PadButton.R4, "key.irons_spellbooks.spellbook_cast", PadButton.R5, "key.irons_spellbooks.spell_wheel", PadButton.LPAD, QUICK, PadButton.RPAD, "key.push_to_talk");
        put(When.RIDE, PadButton.X, BOOST);
        put(When.FLY, PadButton.X, BOOST, PadButton.B, "key.dragon_down", PadButton.L1, "key.dragon_fireAttack", PadButton.R1, "key.dragon_strike");
        load();
    }

    private Bindings() {}

    private static void put(When when, Object... pairs) {
        for (int k = 0; k < pairs.length; k += 2) usual.get(when).put((PadButton) pairs[k], (String) pairs[k + 1]);
    }

    static void load() {
        for (When when : When.values()) set.put(when, new EnumMap<>(usual.get(when)));
        if (!DeckConfig.SPEC.isLoaded()) return;
        for (String line : DeckConfig.buttons.get()) {
            String[] parts = line.split("[.=]", 3);
            try {
                set.get(When.valueOf(parts[0])).put(PadButton.valueOf(parts[1]), parts[2]);
            } catch (RuntimeException e) {
                com.mojang.logging.LogUtils.getLogger().warn("Not a Deck button: {}", line);
            }
        }
    }

    private static void save() {
        List<String> lines = new ArrayList<>();
        set.forEach((when, all) -> all.forEach((button, action) -> {
            if (!action.equals(usual.get(when).get(button))) lines.add(when + "." + button + "=" + action);
        }));
        DeckConfig.buttons.set(lines);
        DeckConfig.buttons.save();
    }

    public static void change(When when, PadButton button, String action) {
        set.get(when).put(button, action);
        save();
    }

    public static void reset() {
        for (When when : When.values()) set.put(when, new EnumMap<>(usual.get(when)));
        save();
    }

    public static boolean changed() {
        return !set.equals(usual);
    }

    /** What the player is doing. */
    static When now() {
        Player player = Minecraft.getInstance().player;
        Entity mount = player == null ? null : player.getVehicle();
        if (mount == null) return When.FOOT;
        var type = ForgeRegistries.ENTITY_TYPES.getKey(mount.getType());
        return type != null && type.getNamespace().equals("iceandfire") ? When.FLY : When.RIDE;
    }

    /** What a button does, or what it does on foot if nothing else is set or the pack doesn't have it. */
    public static String action(When when, PadButton button) {
        String own = when == When.FOOT ? null : set.get(when).get(button);
        return own != null && exists(own) ? own : set.get(When.FOOT).getOrDefault(button, NONE);
    }

    /** Whether a button does something of its own while riding. */
    public static boolean own(When when, PadButton button) {
        String own = set.get(when).get(button);
        return own != null && exists(own);
    }

    public static boolean exists(String action) {
        return action.startsWith("deck.") || key(action) != null;
    }

    @Nullable
    static KeyMapping key(String name) {
        for (KeyMapping each : Minecraft.getInstance().options.keyMappings) if (each.getName().equals(name)) return each;
        return null;
    }

    public static Component name(String action) {
        String ours = "vatracolonies.deck.action." + action;
        return Component.translatable(I18n.exists(ours) ? ours : action);
    }

    /** Everything a button can be set to: our own first, then every key setting of the game and its mods, by group. */
    public static List<String> choices() {
        List<String> all = new ArrayList<>(List.of(NONE, QUICK, PAUSE, BACK, NEXT, ROLL));
        KeyMapping[] keys = Minecraft.getInstance().options.keyMappings.clone();
        java.util.Arrays.sort(keys);
        for (KeyMapping each : keys) {
            String group = each.getCategory(), name = each.getName();
            // those only work in windows, or with a mouse
            if (group.contains("jei") || name.contains("structurize") || name.startsWith("key.hotbar") || name.equals("key.forward") || name.equals("key.back") || name.equals("key.left") || name.equals("key.right")) continue;
            all.add(name);
        }
        return all;
    }

    /** The button for an action: what it is now first, then anywhere. */
    @Nullable
    static PadButton button(String action) {
        When now = now();
        for (PadButton each : PadButton.REAL) if (action(now, each).equals(action)) return each;
        for (When when : When.values()) for (PadButton each : PadButton.REAL) if (action.equals(set.get(when).get(each))) return each;
        if (action.equals("key.epicfight.dodge")) return button(ROLL);
        // the same mouse buttons do these
        if (action.equals("key.epicfight.attack") || action.equals("key.epicfight.weapon_innate_skill") || action.equals("key.createbigcannons.fire_controlled_cannon")) return button("key.attack");
        if (action.equals("key.epicfight.guard")) return button("key.use");
        if (action.equals("key.epicfight.mover_skill")) return button("key.jump");
        return QuickMenu.has(action) ? button(QUICK) : null;
    }
}
