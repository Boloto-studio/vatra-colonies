package studio.boloto.vatracolonies.mixin.epicfight;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.hud.AbilityCharge;
import studio.boloto.vatracolonies.hud.SmallShields;
import studio.boloto.vatracolonies.hud.VatraHud;
import yesman.epicfight.client.gui.BattleModeGui;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;

/** Draws the special attack's charge as our own shield, and hides Epic Fight's stamina bar, as the HUD shows it. The bar is only drawn when the highest stamina is above 0. */
@Mixin(value = BattleModeGui.class, remap = false)
public class BattleModeGuiMixin {
    @Shadow
    private int sliding;

    /** Like the rest of the HUD. */
    @Inject(method = "renderGui", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$notBehindMenus(LocalPlayerPatch player, GuiGraphics g, float partial, CallbackInfo info) {
        if (net.minecraft.client.Minecraft.getInstance().screen instanceof studio.boloto.vatracolonies.menus.MenuScreen) info.cancel();
        else if (VatraHud.on()) SmallShields.begin();
    }

    @Inject(method = "drawWeaponInnateIcon", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$shield(LocalPlayerPatch player, SkillContainer container, GuiGraphics g, float partial, CallbackInfo info) {
        if (!VatraHud.on()) return;
        info.cancel();
        AbilityCharge.draw(player, container, g, partial, sliding);
    }

    @Redirect(method = "renderGui", at = @At(value = "INVOKE", target = "Lyesman/epicfight/client/world/capabilites/entitypatch/player/LocalPlayerPatch;getMaxStamina()F", ordinal = 0), remap = false)
    private float vatra$noStaminaBar(LocalPlayerPatch player) {
        return VatraHud.on() ? 0 : player.getMaxStamina();
    }

    /** Berserker, guard, technician and the others: small shields beside the big one. */
    @Redirect(method = "renderGui", at = @At(value = "INVOKE", target = "Lyesman/epicfight/skill/Skill;drawOnGui(Lyesman/epicfight/client/gui/BattleModeGui;Lyesman/epicfight/skill/SkillContainer;Lnet/minecraft/client/gui/GuiGraphics;FF)V"))
    private void vatra$smallShields(Skill skill, BattleModeGui gui, SkillContainer container, GuiGraphics g, float x, float y) {
        if (!VatraHud.on() || !SmallShields.draw(gui, skill, container, g)) skill.drawOnGui(gui, container, g, x, y);
    }
}
