package studio.boloto.vatracolonies.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;

/** The weapon's special attack, bottom right: a small round shield whose groove fills with embers. A fire burns on top when it is ready. Only loaded when Epic Fight is there. */
public final class AbilityCharge {
    private static final int W = 60, H = 68, X = 30, Y = 38;
    private static final String[] FIRE = {".....E.....", ".....EE....", "....EFE....", "....EFFE...", "...EFFFE...", "..EEFGFFE..", "..EFFGGFE..", ".EFFGHGFFE.", ".EFGGHHGFE.", "EEFGHHHGFEE", "EFFGHWWHGFE",
            ".EFGHWWHGFE", "..EFGHHGFE."};
    /** The pixels of the groove: x, y, how far round from the top (0 to 1000) and how far from its inner edge (0 to 100). */
    private static final int[] GROOVE = groove();

    private AbilityCharge() {}

    private static int[] groove() {
        java.util.stream.IntStream.Builder all = java.util.stream.IntStream.builder();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double dx = x + .5 - X, dy = y + .5 - Y, far = Math.hypot(dx, dy);
            if (far <= 14.6 || far >= 18.3) continue;
            double round = Math.atan2(dx, -dy) / (Math.PI * 2);
            all.add(x).add(y).add((int) ((round < 0 ? round + 1 : round) * 1000)).add((int) ((far - 14.6) / 3.7 * 100));
        }
        return all.build().toArray();
    }

    /** @param sliding how far Epic Fight has slid its own pieces out of the screen, 0 to 28 */
    public static void draw(LocalPlayerPatch player, SkillContainer container, GuiGraphics g, float partial, int sliding) {
        Skill skill = container.getSkill();
        if (skill == null) return;
        HudLook look = HudLook.now();
        boolean full = player.getOriginal().isCreative() || container.isFull(), running = container.isActivated();
        boolean usable = !container.isDisabled() && skill.checkExecuteCondition(player);
        float charge = full || running ? 1 : Math.min(1, container.getResource(partial));
        String above = "";
        if (running && (skill.getActivateType() == Skill.ActivateType.DURATION || skill.getActivateType() == Skill.ActivateType.DURATION_INFINITE)) {
            above = String.valueOf((container.getRemainDuration() + 19) / 20);
            if (container.getRemainDuration() > 0) charge = Math.min(1, container.getDurationRatio(partial));
        } else if (!full && charge > 0) above = String.valueOf((int) (charge * 100));
        boolean ready = full && usable && above.isEmpty();
        int beat = HudConfig.calm() ? 0 : (int) (Util.getMillis() / 90);

        g.pose().pushPose();
        g.pose().translate(g.guiWidth() - W - 3, g.guiHeight() - H + sliding * 2.6F, 0);
        for (int y = Y - 20; y < Y + 20; y++) {
            int out = half(y, 20), in = half(y, 13);
            if (out > 0) g.fill(X - out, y, X + out, y + 1, 0xFF120A07);
            if (in > 0) g.fill(X - in, y, X + in, y + 1, full ? 0xFF2C120A : 0xFF140C08);
        }
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float dim = !usable ? .55F : full || running ? 1 : .72F;
        g.setColor(1.75F * dim, (usable ? 1.55F : 1.7F) * dim, (usable ? 1.25F : 1.7F) * dim, usable ? 1.5F : .8F);
        g.blit(skill.getSkillTexture(), X - 11, Y - 11, 22, 22, 0, 0, 1, 1, 1, 1);
        g.setColor(1, 1, 1, 1);
        g.blit(look.picture("ability/", ""), 0, 0, 0, 0, W, H, W, H);

        int until = Math.round(charge * 1000);
        for (int k = 0; k < GROOVE.length; k += 4) {
            int x = GROOVE[k], y = GROOVE[k + 1], round = GROOVE[k + 2], out = GROOVE[k + 3], c;
            if (round >= until) c = out < 75 ? 0x0C0705 : 0x261810;
            else {
                boolean spark = (x * 7 + y * 13 + beat * 5) % 11 == 0 || charge < 1 && until - round < 30;
                c = look.flame(spark ? 'W' : out < 30 ? 'G' : out < 65 ? 'H' : 'F');
                if (!usable) {
                    int grey = ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 5;
                    c = grey << 16 | grey << 8 | grey;
                }
            }
            g.fill(x, y, x + 1, y + 1, 0xFF000000 | c);
        }
        if (ready) fire(g, look, beat);
        Paint p = new Paint(g).at(0, 0);
        if (!above.isEmpty()) p.text(above, X - Paint.width(above) / 2, Y - 35, Paint.TITLE, 1);
        if (skill.getMaxStack() > 1) for (int k = 0; k < container.getStack(); k++) {
            int x = X - container.getStack() * 2 + k * 4 + 1;
            p.rect(x, Y + 21, 2, 1, look.flame('H'));
            p.rect(x, Y + 22, 2, 1, look.flame('G'));
        }
        g.pose().popPose();
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    /** Half the width of a circle around the middle in one line. */
    private static int half(int y, int radius) {
        double dy = y + .5 - Y, left = radius * radius - dy * dy;
        return left <= 0 ? 0 : (int) Math.round(Math.sqrt(left));
    }

    private static void fire(GuiGraphics g, HudLook look, int beat) {
        for (int j = 0; j < FIRE.length; j++) {
            if (j < 2 && (beat * 7 + j * 3) % 5 < 2) continue;
            int sway = j < 9 ? (int) Math.round(Math.sin(beat * 1.9 + j * .55) * 1.15 * (13 - j) / 13) : 0;
            for (int i = 0; i < 11; i++) {
                char c = FIRE[j].charAt(i);
                if (c != '.') g.fill(X - 5 + i + sway, Y - 37 + j, X - 4 + i + sway, Y - 36 + j, 0xFF000000 | look.flame(c));
            }
        }
    }
}
