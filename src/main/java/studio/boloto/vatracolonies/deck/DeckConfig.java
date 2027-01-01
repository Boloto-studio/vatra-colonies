package studio.boloto.vatracolonies.deck;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

/** config/vatracolonies-deck.toml, only there on a Steam Deck. Players change it on the settings' Steam Deck page. */
public final class DeckConfig {
    public enum Gyro {OFF, STICK, BOW, ALWAYS}

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue on, lookDown, padLook, hints, gyroSide, gyroUp;
    public static final ForgeConfigSpec.IntValue look, up, aim, leftRest, rightRest, gyroSpeed, padSpeed;
    public static final ForgeConfigSpec.EnumValue<Gyro> gyro;
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> buttons;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        on = b.comment("Vatra's own Steam Deck controls. Off: only what Steam's button layout sends.").define("deckControls", true);
        hints = b.comment("Show which button does what at the bottom of menus.").define("buttonHints", true);
        look = b.comment("How fast the right stick looks around, in percent.").defineInRange("lookSpeed", 100, 20, 300);
        up = b.comment("How fast it looks up and down, in percent of that.").defineInRange("lookUpSpeed", 65, 20, 150);
        aim = b.comment("How fast it looks around while a bow is drawn, in percent.").defineInRange("aimSpeed", 45, 10, 100);
        lookDown = b.comment("Turn up and down around.").define("lookUpsideDown", false);
        leftRest = b.comment("How far the left stick has to move before anything happens, in percent.").defineInRange("leftStickRest", 12, 0, 50);
        rightRest = b.comment("The same for the right stick.").defineInRange("rightStickRest", 10, 0, 50);
        padLook = b.comment("The right trackpad looks around.").define("trackpadLooks", true);
        padSpeed = b.comment("How fast the right trackpad is, in percent.").defineInRange("trackpadSpeed", 100, 20, 300);
        gyro = b.comment("Aim by tilting the Deck: OFF, STICK (while a thumb rests on the right stick), BOW (while a bow is drawn) or ALWAYS.").defineEnum("tiltToAim", Gyro.STICK);
        gyroSpeed = b.comment("How far the view turns for every degree the Deck does, in percent.").defineInRange("tiltSpeed", 200, 50, 600);
        gyroSide = b.define("tiltSidewaysAround", false);
        gyroUp = b.define("tiltUpAround", false);
        buttons = b.comment("Buttons the player changed: \"when.BUTTON=action\".").defineListAllowEmpty(List.of("buttons"), List::of, each -> each instanceof String);
        SPEC = b.build();
    }

    private DeckConfig() {}

    public static boolean on() {
        return SPEC.isLoaded() && on.get();
    }
}
