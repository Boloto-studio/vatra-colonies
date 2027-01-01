package studio.boloto.vatracolonies.flight;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.ForgeConfigSpec;

/** serverconfig/vatracolonies-flight.toml (players get the server's values) and config/vatracolonies-flight-view.toml. */
public final class FlightConfig {
    public static final ForgeConfigSpec SPEC, VIEW;
    private static final ForgeConfigSpec.BooleanValue ON;
    static final Numbers YOUNG_DRAGON, OLD_DRAGON, HIPPOGRYPH, AMPHITHERE;
    private static final ForgeConfigSpec.DoubleValue LIGHTNING;
    private static final ForgeConfigSpec.IntValue TILT, FOV, SOUND;
    private static final ForgeConfigSpec.IntValue TRAILS;
    private static final ForgeConfigSpec.BooleanValue BODIES, BOOSTS;
    private static final ForgeConfigSpec.DoubleValue COST, AIR_SECONDS, GROUND_SECONDS, REFILL, REST, GALLOP, SURGE;
    private static final ForgeConfigSpec.IntValue CLOTH, SHAKE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        ON = b.comment("Ridden dragons, hippogryphs and amphitheres fly with weight: diving gives speed, climbing costs it, turns are wide and banked.",
                "false = the way Ice and Fire does it.").define("on", true);
        YOUNG_DRAGON = new Numbers(b, "youngDragon", "A dragon of 50 days, the youngest that can be ridden. Between 50 and 125 days it grows into the old one.", 28, 56, 7, 105, .32, .20, 16, .8, 6);
        OLD_DRAGON = new Numbers(b, "oldDragon", "A dragon of 125 days or more.", 38, 72, 9, 75, .25, .16, 16, .75, 6);
        HIPPOGRYPH = new Numbers(b, "hippogryph", "Light and quick.", 23, 46, 5, 150, .45, .28, 16, .9, 5);
        AMPHITHERE = new Numbers(b, "amphithere", "A long glider.", 25, 54, 6, 125, .36, .24, 15, .7, 7);
        LIGHTNING = b.comment("Lightning dragons are this many times as fast as the other dragons.").defineInRange("lightningDragon", 1.1, .5, 2);
        b.comment("Every animal a player steers has stamina for short bursts of speed. Each one has up to a quarter more or less of it than 100, and is up to 12 percent stronger or weaker.").push("bursts");
        BOOSTS = b.define("on", true);
        COST = b.comment("Stamina for one burst. An average animal has 100.").defineInRange("cost", 40D, 1, 100);
        AIR_SECONDS = b.comment("How long one lasts in the air.").defineInRange("airSeconds", 2.6, .5, 20);
        GROUND_SECONDS = b.comment("How long one lasts on the ground.").defineInRange("groundSeconds", 3.5, .5, 20);
        REST = b.comment("Seconds after a burst until stamina comes back.").defineInRange("rest", 2D, 0, 60);
        REFILL = b.comment("Seconds from empty to full.").defineInRange("refill", 20D, 1, 600);
        GALLOP = b.comment("How much faster on the ground: 0.6 = 60 percent.").defineInRange("gallop", .6, 0, 3);
        SURGE = b.comment("The speed it reaches in the air, in full dives: 1.15 = a little faster than its fastest dive.").defineInRange("airSpeed", 1.15, .5, 2);
        b.pop();
        SPEC = b.build();

        b = new ForgeConfigSpec.Builder();
        TILT = b.comment("How much the camera leans into turns while flying a mount, in percent of the mount's own lean. 0 keeps the horizon level, better against motion sickness.")
                .defineInRange("cameraTilt", 30, 0, 100);
        FOV = b.comment("How much wider the view gets in a full dive, in percent. 0 = off.").defineInRange("speedView", 18, 0, 50);
        SOUND = b.comment("How loud the wind is in a full dive, in percent. 0 = off.").defineInRange("windSound", 70, 0, 100);
        TRAILS = b.comment("How strong the ribbons of air behind the wing tips are, in percent. 0 = off.").defineInRange("wingTrails", 100, 0, 200);
        BODIES = b.comment("Flying creatures beat, glide, fold and flare their wings by what they really do. false = Ice and Fire's own wing beat.").define("flyingAnimations", true);
        CLOTH = b.comment("How much the back of the wings flutters in the wind, in percent. 0 = off.").defineInRange("wingFlutter", 100, 0, 300);
        SHAKE = b.comment("How much the view shakes with the wing beats of a burst, in percent. 0 = off.").defineInRange("burstShake", 100, 0, 200);
        VIEW = b.build();
    }

    private FlightConfig() {}

    static boolean on() {
        return SPEC.isLoaded() && ON.get();
    }

    static double lightning() {
        return LIGHTNING.get();
    }

    static float tilt() {
        return VIEW.isLoaded() ? TILT.get() / 100F : 0;
    }

    static float fov() {
        return VIEW.isLoaded() ? FOV.get() / 100F : 0;
    }

    static float sound() {
        return VIEW.isLoaded() ? SOUND.get() / 100F : 0;
    }

    static float trails() {
        return VIEW.isLoaded() ? TRAILS.get() / 100F : 0;
    }

    public static boolean boosts() {
        return SPEC.isLoaded() && BOOSTS.get();
    }

    public static float boostCost() {
        return COST.get().floatValue();
    }

    public static double boostSeconds(boolean air) {
        return air ? AIR_SECONDS.get() : GROUND_SECONDS.get();
    }

    public static double boostRest() {
        return REST.get();
    }

    public static float boostRefill() {
        return REFILL.get().floatValue();
    }

    public static double gallop() {
        return GALLOP.get();
    }

    static double surge() {
        return SURGE.get();
    }

    /** One of ours, flying by FlightModel right now. */
    public static boolean flyer(LivingEntity mount) {
        return mount instanceof FlyingBody && Flights.ours(mount);
    }

    /** One of ours in the air, whoever is on it. */
    public static boolean airborne(LivingEntity mount) {
        return mount instanceof FlyingBody && Flights.inAir(mount);
    }

    static float cloth() {
        return VIEW.isLoaded() && bodies() ? CLOTH.get() / 100F : 0;
    }

    static float shake() {
        return VIEW.isLoaded() ? SHAKE.get() / 100F : 0;
    }

    static boolean bodies() {
        return on() && VIEW.isLoaded() && BODIES.get();
    }

    /** One creature's numbers, see FlightModel.Creature. */
    static final class Numbers {
        private final ForgeConfigSpec.DoubleValue cruise, dive, hover, turn, nimble, grip, pull, beat, wind;

        Numbers(ForgeConfigSpec.Builder b, String name, String about, double cruise, double dive, double hover, double turn, double nimble, double grip, double pull, double beat, double wind) {
            b.comment(about).push(name);
            this.cruise = b.comment("Speed with W held, flying level, in blocks a second. A sprinting player does 5.6, an elytra with rockets about 33.").defineInRange("cruise", cruise, 5, 100);
            this.dive = b.comment("The most it reaches straight down with folded wings (the dragon's down key).").defineInRange("dive", dive, 10, 150);
            this.hover = b.comment("Slower than this it hovers instead of gliding.").defineInRange("hover", hover, 1, 30);
            this.turn = b.comment("Degrees a second at most.").defineInRange("turn", turn, 10, 720);
            this.nimble = b.comment("How quickly it answers the mouse: 0.05 = like a ship, 1 = at once.").defineInRange("nimble", nimble, .05, 1);
            this.grip = b.comment("How quickly its path follows its nose: 0.05 = slides far through a turn, 1 = on rails.").defineInRange("grip", grip, .05, 1);
            this.pull = b.comment("How fast it gains speed downwards and loses it upwards, in blocks a second, each second.").defineInRange("pull", pull, 2, 60);
            this.beat = b.comment("Strength of the hard wing beats (Space), as a share of the pull.").defineInRange("beat", beat, 0, 3);
            this.wind = b.comment("Seconds of hard wing beats until they are down to a third. They come back while it glides or cruises.").defineInRange("breath", wind, 1, 120);
            b.pop();
        }

        FlightModel.Creature get() {
            return new FlightModel.Creature(cruise.get(), Math.max(dive.get(), cruise.get() * 1.05), Math.min(hover.get(), cruise.get() * .7), turn.get(), nimble.get(), grip.get(), pull.get(), beat.get(), wind.get());
        }
    }
}
