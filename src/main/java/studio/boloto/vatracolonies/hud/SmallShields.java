package studio.boloto.vatracolonies.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import studio.boloto.vatracolonies.mixin.epicfight.RevelationSkillAccessor;
import yesman.epicfight.client.gui.BattleModeGui;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKeys;
import yesman.epicfight.skill.guard.GuardSkill;
import yesman.epicfight.skill.identity.RevelationSkill;
import yesman.epicfight.skill.passive.BerserkerSkill;
import yesman.epicfight.skill.passive.PassiveSkill;

/** The other skills that have something to show, as small shields left of {@link AbilityCharge}. Only loaded when Epic Fight is there. */
public final class SmallShields {
    private static final int W = 28, H = 30, MID = 14, IN_A_ROW = 4;
    private static final int[] GROOVE = groove();
    private static int drawn;

    private SmallShields() {}

    private static int[] groove() {
        java.util.stream.IntStream.Builder all = java.util.stream.IntStream.builder();
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            double dx = x + .5 - MID, dy = y + .5 - MID, far = Math.hypot(dx, dy);
            if (far <= 8.3 || far >= 10.8) continue;
            double round = Math.atan2(dx, -dy) / (Math.PI * 2);
            all.add(x).add(y).add((int) ((round < 0 ? round + 1 : round) * 1000)).add((int) ((far - 8.3) / 2.5 * 100));
        }
        return all.build().toArray();
    }

    public static void begin() {
        drawn = 0;
    }

    /** @return false for a skill of another mod that draws something of its own */
    public static boolean draw(BattleModeGui gui, Skill skill, SkillContainer container, GuiGraphics g) {
        float fill;
        String text = "";
        if (skill instanceof BerserkerSkill) {
            LivingEntity player = container.getExecuter().getOriginal();
            fill = 1 - player.getHealth() / player.getMaxHealth();
            text = (int) Math.floor(fill * 100) + "%";
        } else if (skill instanceof GuardSkill) {
            float penalty = container.getDataManager().getDataValue(SkillDataKeys.PENALTY.get());
            fill = penalty / 3;
            text = "x" + Math.round(penalty * 10) / 10F;
        } else if (skill instanceof RevelationSkill) {
            LivingEntity target = container.getExecuter().getTarget();
            if (target == null) return true;
            RevelationSkillAccessor needs = (RevelationSkillAccessor) skill;
            int all = needs.vatra$needed().getOrDefault(target.getType(), needs.vatra$usuallyNeeded());
            int left = container.getRemainDuration() > 0 ? 0 : all - container.getDataManager().getDataValue(SkillDataKeys.STACKS.get());
            fill = all <= 0 ? 1 : 1 - left / (float) all;
            text = String.valueOf(left);
        } else if (skill instanceof PassiveSkill) {
            float all = container.getMaxResource();
            fill = container.isActivated() || all <= 0 ? 1 : container.getResource() / all;
            if (!container.isActivated()) text = String.valueOf(Math.round(all - container.getResource()));
        } else {
            return false;
        }
        paint(skill, g, Math.max(0, Math.min(1, fill)), text, gui.getSlidingProgression());
        return true;
    }

    private static void paint(Skill skill, GuiGraphics g, float fill, String text, int sliding) {
        HudLook look = HudLook.now();
        int beat = HudConfig.calm() ? 0 : (int) (Util.getMillis() / 90);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() - 66 - W - drawn % IN_A_ROW * (W + 1), g.guiHeight() - H - 3 - drawn / IN_A_ROW * (H + 2) + sliding * 2.6F, 0);
        drawn++;
        for (int y = 3; y < 25; y++) {
            double dy = y + .5 - MID;
            int half = (int) Math.round(Math.sqrt(Math.max(0, 121 - dy * dy)));
            g.fill(MID - half, y, MID + half, y + 1, fill >= 1 ? 0xFF2C120A : 0xFF140C08);
        }
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1.75F, 1.55F, 1.25F, 1.5F);
        g.blit(skill instanceof GuardSkill ? yesman.epicfight.gameasset.EpicFightSkills.GUARD.getSkillTexture() : skill.getSkillTexture(), MID - 7, MID - 7, 14, 14, 0, 0, 1, 1, 1, 1);
        g.setColor(1, 1, 1, 1);
        g.blit(look.picture("ability/", "_small"), 0, 0, 0, 0, W, H, W, H);
        int until = Math.round(fill * 1000);
        for (int k = 0; k < GROOVE.length; k += 4) {
            int x = GROOVE[k], y = GROOVE[k + 1], out = GROOVE[k + 3], c = 0x0C0705;
            if (GROOVE[k + 2] < until) c = look.flame((x * 7 + y * 13 + beat * 5) % 11 == 0 ? 'W' : out < 32 ? 'G' : out < 68 ? 'H' : 'F');
            g.fill(x, y, x + 1, y + 1, 0xFF000000 | c);
        }
        if (!text.isEmpty()) new Paint(g).at(0, 0).text(text, MID - Paint.width(text) / 2, H - 8, Paint.TITLE, 1);
        g.pose().popPose();
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
