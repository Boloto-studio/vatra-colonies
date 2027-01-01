package studio.boloto.vatracolonies.deck;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.menus.Art;

/** Hold a button and point the right stick, or slide a finger over the left trackpad: a ring with the things that are needed less often. */
final class QuickMenu {
    private record Thing(String action, String item) {}

    private record Page(String name, List<Thing> things) {}

    private static final List<Page> ALL = List.of(
            new Page("me", List.of(new Thing("key.ftbquests.quests", "writable_book"), new Thing("key.puffish_skills.open", "experience_bottle"), new Thing("key.kindred.open_roster", "lead"),
                    new Thing("key.astikorcartsredux.action", "chest_minecart"), new Thing("key.chat", "paper"), new Thing("key.playerlist", "player_head"),
                    new Thing("gui.xaero_new_waypoint", "compass"), new Thing("key.screenshot", "painting"))),
            new Page("fight", List.of(new Thing("key.recruits.command_screen_key", "iron_sword"), new Thing("key.cataclysm.helmet_ability", "iron_helmet"), new Thing("key.cataclysm.chestplate_ability", "iron_chestplate"),
                    new Thing("key.cataclysm.boots_ability", "iron_boots"), new Thing("key.cataclysm.ability", "nether_star"), new Thing("key.epicfight.switch_mode", "shield"),
                    new Thing("key.createbigcannons.pitch_mode", "fire_charge"), new Thing("key.swapOffhand", "totem_of_undying"))),
            new Page("tools", List.of(new Thing("key.smallships.ship_sail", "oak_boat"),
                    new Thing("key.valkyrienskies.ship_cruise", "map"), new Thing("key.minecolonies.toggle_goggles", "minecolonies:build_goggles"), new Thing("key.mute_microphone", "goat_horn"),
                    new Thing("key.pickItem", "spyglass"), new Thing("key.smoothCamera", "ender_eye"))));

    @Nullable
    private static PadButton opener;
    private static List<Page> pages = List.of();
    private static int page, chosen = -1;
    private static long since;

    private QuickMenu() {}

    static boolean has(String action) {
        for (Page each : ALL) for (Thing thing : each.things) if (thing.action.equals(action)) return true;
        return false;
    }

    static boolean open() {
        return opener != null;
    }

    static void open(PadButton with) {
        if (opener != null) return;
        List<Page> all = new ArrayList<>();
        for (Page each : ALL) {
            List<Thing> there = each.things.stream().filter(thing -> Bindings.key(thing.action) != null).toList();
            if (!there.isEmpty()) all.add(new Page(each.name, there));
        }
        if (all.isEmpty()) return;
        pages = all;
        page = 0; // always the same way to the same thing
        chosen = -1;
        opener = with;
        since = System.nanoTime();
        sound(1.2F);
    }

    /** @param take whether to do what is pointed at */
    static void close(boolean take) {
        if (opener == null) return;
        Thing thing = take && chosen >= 0 ? pages.get(page).things.get(chosen) : null;
        opener = null;
        if (thing == null) return;
        sound(1);
        // the list of players is only there while its key is held
        VirtualKeys.tap(Bindings.key(thing.action), thing.action.equals("key.playerlist") ? 80 : 2);
    }

    /** @return whether the button belongs to the menu while it is open */
    static boolean button(PadButton button) {
        switch (button) {
            case L1, LEFT -> turn(-1);
            case R1, RIGHT -> turn(1);
            case B -> close(false);
            case A, RPAD -> close(true);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void turn(int by) {
        page = Math.floorMod(page + by, pages.size());
        chosen = -1;
        sound(1.4F);
    }

    static void aim(float[] right, PadReader.State pad) {
        double x = right[0], y = right[1];
        if (right[2] < .35F) {
            if (!pad.sensor(PadButton.LPAD_TOUCH) || Math.hypot(pad.lpx(), pad.lpy()) < .3) return; // stays on what was pointed at last
            x = pad.lpx();
            y = pad.lpy();
        }
        int count = pages.get(page).things.size(), next = Math.floorMod((int) Math.round(Math.atan2(x, y) / (2 * Math.PI) * count), count);
        if (next != chosen) sound(1.6F);
        chosen = next;
    }

    private static void sound(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ROTATE_ITEM, pitch, .25F));
    }

    static Component name(String action) {
        return Bindings.name(action);
    }

    // ---- drawing

    static void draw(GuiGraphics g) {
        if (opener == null) return;
        Minecraft game = Minecraft.getInstance();
        int width = g.guiWidth(), height = g.guiHeight();
        float in = Mth.clamp((System.nanoTime() - since) / 120e6F, 0, 1), small = Math.min(1, Math.min(width / 400F, height / 250F));
        in = 1 - (1 - in) * (1 - in);
        g.fill(0, 0, width, height, (int) (in * 110) << 24 | 0x140A05);
        g.pose().pushPose();
        g.pose().translate(width / 2F, height / 2F, 300);
        g.pose().scale(small, small, 1);
        Page now = pages.get(page);
        int count = now.things.size();
        for (int k = 0; k < count; k++) {
            double angle = 2 * Math.PI * k / count;
            tile(g, now.things.get(k), (int) Math.round(Math.sin(angle) * 128 * (.7 + .3 * in)), (int) Math.round(-Math.cos(angle) * 88 * (.7 + .3 * in)), k == chosen);
        }
        Art.panel(g, Art.PAPER, -62, -27, 124, 54);
        Art.centered(g, Component.translatable("vatracolonies.deck.quick." + now.name).getString(), 0, -19, Art.INK, 0);
        String says = chosen < 0 ? Component.translatable("vatracolonies.deck.quick.how").getString() : name(now.things.get(chosen).action).getString();
        Art.centered(g, Art.shorten(says, 110), 0, -6, chosen < 0 ? 0xFF7A4F33 : Art.WAX, 0);
        if (pages.size() > 1) {
            DeckGlyphs.draw(g, PadButton.L1, -54, 7);
            DeckGlyphs.draw(g, PadButton.R1, 37, 7);
            for (int k = 0; k < pages.size(); k++) g.fill(-pages.size() * 5 + k * 10 + 2, 11, -pages.size() * 5 + k * 10 + 8, 17, k == page ? Art.WAX : 0xFFCFA186);
        }
        g.pose().popPose();
    }

    private static void tile(GuiGraphics g, Thing thing, int x, int y, boolean on) {
        int w = 88, h = 34;
        g.pose().pushPose();
        g.pose().translate(x, y - (on ? 2 : 0), 0);
        g.fill(-w / 2 - 1, -h / 2 - 1, w / 2 + 1, h / 2 + 1, on ? Art.GOLD : Art.DARK);
        g.fill(-w / 2, -h / 2, w / 2, h / 2, on ? 0xFF93171D : 0xFF683F23);
        g.fill(-w / 2, -h / 2, w / 2, -h / 2 + 1, on ? 0xFFCC443B : 0xFF936946);
        g.fill(-w / 2, h / 2 - 2, w / 2, h / 2, on ? 0xFF7D0D19 : 0xFF45230F);
        ResourceLocation id = new ResourceLocation(thing.item);
        g.renderFakeItem(new ItemStack(ForgeRegistries.ITEMS.containsKey(id) ? ForgeRegistries.ITEMS.getValue(id) : net.minecraft.world.item.Items.PAPER), -8, -14);
        g.pose().translate(0, 0, 200);
        Art.centered(g, Art.shorten(name(thing.action).getString(), w - 6), 0, 5, on ? 0xFFFFFFFF : Art.PALE_GOLD, Art.SHADOW);
        g.pose().popPose();
    }
}
