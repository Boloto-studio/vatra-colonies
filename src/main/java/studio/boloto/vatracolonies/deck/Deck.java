package studio.boloto.vatracolonies.deck;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import org.lwjgl.glfw.GLFW;

/** The Steam Deck's controls: looks at them once per picture and hands them to the game, a window or the quick menu. Nothing here runs on other computers. */
public final class Deck {
    /** What the player used last. A finger counts as the Deck. */
    enum Hand {DECK, KEYBOARD}

    private static boolean started, loaded, away = true;
    private static Hand hand = Hand.DECK;
    private static long last, buttons;
    private static final Map<PadButton, String> held = new EnumMap<>(PadButton.class);
    private static boolean running, slow;
    private static float moveX, moveY;
    private static double padX, padY;
    private static boolean padWas;
    private static Screen seen;
    private static final boolean FIGHT = ModList.get().isLoaded("epicfight"), SPELLS = ModList.get().isLoaded("irons_spellbooks");

    private Deck() {}

    public static void start() {
        if (started) return;
        started = true;
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, DeckConfig.SPEC, "vatracolonies-deck.toml");
        PadReader.start();
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Deck::onFrame);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Deck::onWalk);
        MinecraftForge.EVENT_BUS.addListener(Deck::onTick);
        DeckScreens.start();
    }

    static boolean running() {
        return started && DeckConfig.on();
    }

    static boolean keyboard() {
        return hand == Hand.KEYBOARD;
    }

    static void used(Hand now) {
        if (hand == now) return;
        hand = now;
        if (now == Hand.KEYBOARD) letGo();
    }

    /** Something reached the game, so no menu of Steam's is in front of it. */
    static void awake() {
        SteamMenus.closed();
    }

    private static void letGo() {
        VirtualKeys.releaseAll();
        VirtualMouse.release();
        held.clear();
        running = false;
        moveX = moveY = 0;
    }

    private static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) VirtualKeys.tick();
    }

    private static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft game = Minecraft.getInstance();
        if (!running()) {
            if (!held.isEmpty()) letGo();
            PadReader.motion = PadReader.MOTION_OFF;
            return;
        }
        if (!loaded) {
            loaded = true;
            Bindings.load();
        }
        long now = System.nanoTime();
        float passed = Math.min(.1F, (now - last) / 1e9F);
        last = now;
        PadReader.State pad = PadReader.now;
        long fresh = PadReader.takePressed(), all = pad.buttons() | fresh, before = buttons;
        InputGate.frame(now, pad);
        TouchHand.frame(now);
        boolean steam = SteamMenus.open(pad, all, before, now);
        if (!game.isWindowActive() || steam || game.getOverlay() != null) {
            if (!away) letGo();
            away = true;
            buttons = pad.buttons();
            PadReader.motion = PadReader.MOTION_OFF;
            return;
        }
        away = false;
        buttons = all;
        // pressed again since the last picture: let go and pressed in one
        long down = all & ~before | fresh, up = before & (~all | fresh);
        float[] left = rest(pad.lx(), pad.ly(), DeckConfig.leftRest.get()), right = rest(pad.rx(), pad.ry(), DeckConfig.rightRest.get());
        if (down != 0 || left[2] > .2F || right[2] > .2F || pad.sensor(PadButton.RPAD_TOUCH)) used(Hand.DECK);

        if (game.screen != seen) { // buttons held through a change do nothing in the new window
            seen = game.screen;
            heldOver(game.screen == null);
            down = 0;
        }
        pointer(game);
        if (game.screen != null) {
            moveX = moveY = 0;
            PadReader.motion = PadReader.MOTION_OFF;
            padWas = false;
            if (hand == Hand.DECK) ScreenPad.frame(game.screen, pad, left, right, down, up, all, passed, now);
            return;
        }
        if (game.player == null) return;
        play(game, pad, left, right, down, up, passed, now);
    }

    private static void heldOver(boolean toGame) {
        VirtualMouse.release();
        QuickMenu.close(false);
        if (toGame) VirtualKeys.again();
        else {
            VirtualKeys.releaseAll();
            held.clear();
            running = false;
        }
    }

    /** The system's own pointer is hidden while the Deck's buttons are used in a window. */
    private static void pointer(Minecraft game) {
        if (game.mouseHandler.isMouseGrabbed()) return;
        long window = game.getWindow().getWindow();
        int wanted = hand == Hand.DECK ? GLFW.GLFW_CURSOR_HIDDEN : GLFW.GLFW_CURSOR_NORMAL;
        if (GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR) != wanted) GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, wanted);
    }

    // ---- in the world

    private static void play(Minecraft game, PadReader.State pad, float[] left, float[] right, long down, long up, float passed, long now) {
        LocalPlayer player = game.player;
        Bindings.When when = Bindings.now();
        for (PadButton each : PadButton.REAL) {
            if ((up & each.mask()) != 0 && held.containsKey(each)) stop(held.remove(each));
            if ((down & each.mask()) == 0) continue;
            if (QuickMenu.open() && QuickMenu.button(each)) continue;
            String action = Bindings.action(when, each);
            held.put(each, action);
            begin(action, each);
        }
        moveX = left[0];
        moveY = left[1];
        walkKeys(game);
        if (running && (left[2] < .4F || moveY < -.1F && !player.isPassenger())) {
            running = false;
            VirtualKeys.release(game.options.keySprint);
        }

        boolean wheel = SPELLS && SpellWheel.open();
        boolean touched = pad.sensor(PadButton.RPAD_TOUCH);
        if (wheel) {
            float[] way = right[2] > .2F ? right : left[2] > .2F ? left : null;
            if (way != null) {
                double w = game.getWindow().getGuiScaledWidth() / 2.0, h = game.getWindow().getGuiScaledHeight() / 2.0, length = Math.hypot(way[0], way[1]);
                VirtualMouse.move(w + way[0] / length * 60, h - way[1] / length * 60);
            }
            if (way == left) moveX = moveY = 0;
        } else if (QuickMenu.open()) {
            QuickMenu.aim(right, pad);
        } else {
            boolean aiming = aiming(player);
            float fast = DeckConfig.look.get() / 100F * (aiming ? DeckConfig.aim.get() / 100F : 1), tall = DeckConfig.up.get() / 100F * (DeckConfig.lookDown.get() ? -1 : 1);
            double x = 0, y = 0;
            if (right[2] > 0) {
                // slow near the middle, and a little extra at the edge for turning round
                float push = right[2], speed = (float) Math.pow(push, 1.8) * 200 + Math.max(0, push - .92F) / .08F * 70;
                x += right[0] / push * speed * fast * passed;
                y -= right[1] / push * speed * fast * tall * passed;
            }
            if (touched && DeckConfig.padLook.get()) {
                if (padWas) {
                    float speed = DeckConfig.padSpeed.get() / 100F * 70 * (aiming ? DeckConfig.aim.get() / 100F : 1);
                    x += (pad.rpx() - padX) * speed;
                    y -= (pad.rpy() - padY) * speed * (DeckConfig.lookDown.get() ? -1 : 1);
                }
                padX = pad.rpx();
                padY = pad.rpy();
            }
            PadReader.motion = switch (DeckConfig.gyro.get()) {
                case OFF -> PadReader.MOTION_OFF;
                case STICK -> PadReader.MOTION_TOUCHED;
                case BOW -> aiming ? PadReader.MOTION_ALWAYS : PadReader.MOTION_OFF;
                case ALWAYS -> PadReader.MOTION_ALWAYS;
            };
            double[] turn = PadReader.takeTurn();
            if (PadReader.motion != PadReader.MOTION_OFF && hand == Hand.DECK) {
                double by = DeckConfig.gyroSpeed.get() / 100.0 * (aiming ? .6 : 1);
                x += turn[0] * by * (DeckConfig.gyroSide.get() ? -1 : 1);
                y += turn[1] * by * (DeckConfig.gyroUp.get() ? -1 : 1);
            }
            if (player.isScoping()) {
                x *= .3;
                y *= .3;
            }
            if (x != 0 || y != 0) player.turn(x / .15, y / .15);
        }
        padWas = touched;
    }

    private static boolean aiming(LocalPlayer player) {
        return player.isScoping() || player.isUsingItem() && (player.getUseItem().getItem() instanceof BowItem || player.getUseItem().getItem() instanceof CrossbowItem)
                || player.getMainHandItem().getItem() instanceof CrossbowItem && CrossbowItem.isCharged(player.getMainHandItem());
    }

    private static void begin(String action, PadButton button) {
        Minecraft game = Minecraft.getInstance();
        switch (action) {
            case Bindings.NONE -> {}
            case Bindings.QUICK -> QuickMenu.open(button);
            case Bindings.PAUSE -> game.pauseGame(false);
            case Bindings.NEXT, Bindings.BACK -> VirtualMouse.scroll((action.equals(Bindings.NEXT) ? -1 : 1) / Math.max(.01, game.options.mouseWheelSensitivity().get()));
            case Bindings.ROLL -> {
                slow = !FIGHT || !FightNow.battle();
                VirtualKeys.press(slow ? game.options.keyShift : Bindings.key("key.epicfight.dodge"));
            }
            default -> {
                KeyMapping key = Bindings.key(action);
                // pressing the stick once keeps the player running until they let it go back
                if (key == game.options.keySprint && !game.options.toggleSprint().get()) running = true;
                VirtualKeys.press(key);
            }
        }
    }

    private static void stop(String action) {
        Minecraft game = Minecraft.getInstance();
        switch (action) {
            case Bindings.QUICK -> QuickMenu.close(true);
            case Bindings.ROLL -> {
                VirtualKeys.release(Bindings.key("key.epicfight.dodge"));
                if (slow) VirtualKeys.release(game.options.keyShift);
            }
            default -> {
                KeyMapping key = Bindings.key(action);
                if (key == null || key == game.options.keySprint && running) return;
                VirtualKeys.release(key);
            }
        }
    }

    /** Other mods ask the walking keys themselves, for the direction of a roll for instance. */
    private static void walkKeys(Minecraft game) {
        boolean mine = hand == Hand.DECK;
        walk(game.options.keyUp, mine && moveY > .35F);
        walk(game.options.keyDown, mine && moveY < -.35F);
        walk(game.options.keyLeft, mine && moveX < -.35F);
        walk(game.options.keyRight, mine && moveX > .35F);
    }

    private static final java.util.Set<KeyMapping> walking = new java.util.HashSet<>();

    private static void walk(KeyMapping key, boolean on) {
        if (on) {
            walking.add(key);
            key.setDown(true);
        } else if (walking.remove(key)) key.setDown(false);
    }

    private static void onWalk(MovementInputUpdateEvent event) {
        if (!running() || hand != Hand.DECK || !(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) return;
        if (moveX == 0 && moveY == 0) return;
        Input input = event.getInput();
        // the stick's circle becomes the keys' square, so that running works in every direction
        float most = Math.max(Math.abs(moveX), Math.abs(moveY)), size = Mth.sqrt(moveX * moveX + moveY * moveY), full = size > .9F ? 1 : size;
        float slowly = player.isMovingSlowly() ? Mth.clamp(.3F + EnchantmentHelper.getSneakingSpeedBonus(player), 0, 1) : 1;
        input.leftImpulse = -moveX / most * full * slowly;
        input.forwardImpulse = moveY / most * full * slowly;
        input.up = moveY > .1F;
        input.down = moveY < -.1F;
        input.left = moveX < -.1F;
        input.right = moveX > .1F;
    }

    /** @return {x, y, how far from 0 to 1}, with the middle and the last bit at the edge cut off */
    private static float[] rest(float x, float y, int percent) {
        float size = Mth.sqrt(x * x + y * y), from = percent / 100F;
        if (size <= from) return new float[3];
        float far = Math.min(1, (size - from) / (.96F - from));
        return new float[]{x / size * far, y / size * far, far};
    }

    /** For the settings page: whether a button is down at the moment. */
    public static boolean pressed(PadButton button) {
        return (buttons & button.mask()) != 0;
    }
}
