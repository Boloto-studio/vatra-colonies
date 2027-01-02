package studio.boloto.vatracolonies.mounts;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.flight.FlightConfig;

/** The burst key, and what the rider's game knows about the mount's stamina. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class MountKeys {
    /** Only while riding, so it can share a key with what isn't possible in the saddle, like sprinting. */
    private static final IKeyConflictContext RIDING = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return Minecraft.getInstance().screen == null && MountBoost.steered(Minecraft.getInstance().player) != null;
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    };
    public static final KeyMapping BOOST = new KeyMapping("key.vatracolonies.mount_boost", RIDING, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_CONTROL, "key.categories.movement");

    private static int id = -1, told;
    private static float left, most = 1, shown = 1, shownO = 1;
    private static boolean riding, hit;

    private MountKeys() {}

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(BOOST);
        }
    }

    private static boolean moved;

    /** Until 1.77 the burst was on Alt and flying down on Ctrl. Whoever still has both there gets them swapped, once; a marker file remembers it. */
    private static void moveOldKeys(Minecraft game) {
        moved = true;
        java.nio.file.Path done = game.gameDirectory.toPath().resolve("config/vatracolonies_keys_moved.txt");
        if (java.nio.file.Files.exists(done)) return;
        for (KeyMapping down : game.options.keyMappings) {
            if (!down.getName().equals("key.dragon_down")) continue;
            if (BOOST.getKey().getValue() != GLFW.GLFW_KEY_LEFT_ALT && !BOOST.isDefault() || down.getKey().getValue() != GLFW.GLFW_KEY_LEFT_CONTROL) break;
            BOOST.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LEFT_CONTROL));
            down.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LEFT_ALT));
            KeyMapping.resetMapping();
            game.options.save();
        }
        try {
            java.nio.file.Files.writeString(done, "Flying down moved to Left Alt and the burst to Left Ctrl. Delete this file to have it done again.\n");
        } catch (java.io.IOException e) {
            org.slf4j.LoggerFactory.getLogger("vatracolonies").warn("Could not write {}", done, e);
        }
    }

    public static void received(Network.MountBreath m) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null || !(game.level.getEntity(m.mount()) instanceof LivingEntity mount)) return;
        if (m.burst() > 0) Burst.begin(mount, m.burst());
        if (game.player == null || game.player.getVehicle() != mount) return;
        if (id != m.mount()) shown = shownO = MountBoost.clampShare(m.left(), m.most());
        id = m.mount();
        left = m.left();
        most = m.most();
    }

    /** 0 to 1, or negative when this mount has none. */
    public static float stamina(LivingEntity mount, float part) {
        if (!FlightConfig.boosts() || MountBoost.steered(Minecraft.getInstance().player) != mount) return -1;
        return id == mount.getId() ? shownO + (shown - shownO) * part : 1;
    }

    /** Whether there is enough for one more burst. */
    public static boolean ready(LivingEntity mount) {
        return id != mount.getId() || left >= FlightConfig.boostCost();
    }

    /** Forge drops the presses of a key like this while Ctrl, Alt or Shift is down, and Ctrl itself is one of those. So the keyboard is asked directly. */
    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && BOOST.getKey().equals(InputConstants.getKey(event.getKey(), event.getScanCode())) && RIDING.isActive()) hit = true;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft game = Minecraft.getInstance();
        if (!moved) moveOldKeys(game);
        LivingEntity mount = MountBoost.steered(game.player);
        boolean pressed = hit;
        hit = false;
        while (BOOST.consumeClick()) pressed = true;
        shownO = shown;
        if (mount == null || !FlightConfig.boosts()) {
            riding = false;
            return;
        }
        shown += (MountBoost.clampShare(left, most) - shown) * .25F;
        if (!riding && told < 2) { // where the key is, the first two times
            told++;
            game.player.displayClientMessage(Component.translatable("vatracolonies.mount.boost_hint", BOOST.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.GOLD)), true);
        }
        riding = true;
        if (pressed) Network.sendToServer(new Network.AskBoost());
    }
}
