package studio.boloto.vatracolonies.flight;

import net.minecraftforge.common.ForgeConfigSpec;

/** serverconfig/vatracolonies-flight.toml (players get the server's values) and config/vatracolonies-flight-view.toml. */
public final class FlightConfig {
    public static final ForgeConfigSpec SPEC, VIEW;
    private static final ForgeConfigSpec.BooleanValue ON;
    static final Numbers YOUNG_DRAGON, OLD_DRAGON, HIPPOGRYPH, AMPHITHERE;
    private static final ForgeConfigSpec.DoubleValue LIGHTNING;
    private static final ForgeConfigSpec.IntValue TILT, FOV, SOUND;
    private static final ForgeConfigSpec.IntValue TRAILS;
    private static final ForgeConfigSpec.BooleanValue BODIES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        ON = b.comment("Ridden dragons, hippogryphs and amphitheres fly with weight: diving gives speed, climbing costs it, turns are wide and banked.",
                "false = the way Ice and Fire does it.").define("on", true);
        YOUNG_DRAGON = new Numbers(b, "youngDragon", "A dragon of 50 days, the youngest that can be ridden. Between 50 and 125 days it grows into the old one.", 28, 56, 7, 105, .32, .20, 16, .8, 6);
        OLD_DRAGON = new Numbers(b, "oldDragon", "A dragon of 125 days or more.", 38, 72, 9, 75, .25, .16, 16, .75, 6);
        HIPPOGRYPH = new Numbers(b, "hippogryph", "Light and quick.", 23, 46, 5, 150, .45, .28, 16, .9, 5);
        AMPHITHERE = new Numbers(b, "amphithere", "A long glider.", 25, 54, 6, 125, .36, .24, 15, .7, 7);
        LIGHTNING = b.comment("Lightning dragons are this many times as fast as the other dragons.").defineInRange("lightningDragon", 1.1, .5, 2);
        SPEC = b.build();

        b = new ForgeConfigSpec.Builder();
        TILT = b.comment("How much the camera leans into turns while flying a mount, in percent of the mount's own lean. 0 keeps the horizon level, better against motion sickness.")
                .defineInRange("cameraTilt", 30, 0, 100);
        FOV = b.comment("How much wider the view gets in a full dive, in percent. 0 = off.").defineInRange("speedView", 18, 0, 50);
        SOUND = b.comment("How loud the wind is in a full dive, in percent. 0 = off.").defineInRange("windSound", 70, 0, 100);
        TRAILS = b.comment("How strong the ribbons of air behind the wing tips are, in percent. 0 = off.").defineInRange("wingTrails", 100, 0, 200);
        BODIES = b.comment("Flying creatures beat, glide, fold and flare their wings by what they really do. false = Ice and Fire's own wing beat.").define("flyingAnimations", true);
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
