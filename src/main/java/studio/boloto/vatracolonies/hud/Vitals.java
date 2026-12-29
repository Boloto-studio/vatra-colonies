package studio.boloto.vatracolonies.hud;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.ModList;

/** The player's numbers, and what the bars show right now: they run after the real numbers. */
final class Vitals {
    enum Bar { HEALTH, STAMINA, MANA, FOOD }

    private static final boolean EPIC = ModList.get().isLoaded("epicfight"), IRON = ModList.get().isLoaded("irons_spellbooks");

    private LocalPlayer who;
    private float realHealth, realMax, realGold, realStamina, realMana, realFood;
    float health, trail, max, gold, stamina, mana, food, air, selected;
    boolean tired;
    private double trailWaits;
    double hitAt = -9;
    private final double[] flashAt = {-9, -9, -9, -9}, shakeAt = {-9, -9, -9, -9};

    void update(LocalPlayer player, double now, float passed) {
        float newHealth = player.getHealth(), newMax = player.getMaxHealth(), newGold = player.getAbsorptionAmount(), newFood = player.getFoodData().getFoodLevel();
        float newStamina = Mth.clamp(EPIC ? EpicStamina.get(player) : 1, 0, 1), newMana = Mth.clamp(IRON ? IronMana.get(player) : 1, 0, 1);
        float newAir = Mth.clamp((float) player.getAirSupply() / player.getMaxAirSupply(), 0, 1);
        if (player != who) { // joined, respawned or changed dimension: no animation
            who = player;
            health = trail = newHealth;
            max = newMax;
            gold = newGold;
            stamina = newStamina;
            mana = newMana;
            food = newFood;
            air = newAir;
            selected = player.getInventory().selected;
            tired = false;
            hitAt = -9;
        } else {
            if (newHealth + newGold < realHealth + realGold - .01F && newMax >= realMax) {
                hitAt = now;
                trailWaits = now + .45;
            }
            if (newHealth >= realHealth + 2 || newGold > realGold) flash(Bar.HEALTH, now);
            if (newFood > realFood) flash(Bar.FOOD, now);
            if (newMana < realMana - .04F) flash(Bar.MANA, now);
            if (newStamina <= .01F && realStamina > .01F) {
                tired = true;
                flash(Bar.STAMINA, now);
                shakeAt[Bar.STAMINA.ordinal()] = now;
            }
            if (newStamina > .3F) tired = false;
        }
        realHealth = newHealth;
        realMax = newMax;
        realGold = newGold;
        realStamina = newStamina;
        realMana = newMana;
        realFood = newFood;

        health = follow(health, newHealth, passed * 14);
        max = follow(max, newMax, passed * 8);
        gold = follow(gold, newGold, passed * 10);
        stamina = follow(stamina, newStamina, passed * 14);
        mana = follow(mana, newMana, passed * 12);
        food = follow(food, newFood, passed * 10);
        air = follow(air, newAir, passed * 14);
        selected = HudConfig.calm() ? player.getInventory().selected : follow(selected, player.getInventory().selected, passed * 30);
        if (trail < health) trail = health;
        else if (now > trailWaits) trail = Math.max(health, trail - passed * Math.max(9, max * .45F));
    }

    private static float follow(float shown, float real, float speed) {
        return Math.abs(real - shown) < .002F ? real : shown + (real - shown) * Math.min(1, speed);
    }

    private void flash(Bar bar, double now) {
        flashAt[bar.ordinal()] = now;
    }

    /** Fades from 1 to 0 after something changed. */
    float glow(Bar bar, double now) {
        return (float) Math.max(0, 1 - (now - flashAt[bar.ordinal()]) / .35);
    }

    int shake(Bar bar, double now) {
        double t = now - shakeAt[bar.ordinal()];
        return t < .3 && !HudConfig.calm() ? (int) Math.round(Math.sin(t * 60) * 1.6 * (1 - t / .3)) : 0;
    }

    /** Fades from 1 to 0 after damage. */
    float hurt(double now, double length) {
        return (float) Math.max(0, 1 - (now - hitAt) / length);
    }

    /** What is left and the most of a thin bar, or null. */
    int[] numbers(Bar bar) {
        return switch (bar) {
            case STAMINA -> EPIC ? EpicStamina.numbers(who) : null;
            case MANA -> IRON ? IronMana.numbers(who) : null;
            case FOOD -> new int[]{Math.round(realFood), 20};
            default -> null;
        };
    }

    int shownHealth() {
        return Mth.ceil(realHealth);
    }

    int shownMax() {
        return Mth.ceil(realMax);
    }

    int shownGold() {
        return Mth.ceil(realGold);
    }

    boolean low() {
        return realHealth / realMax < .3F;
    }
}
