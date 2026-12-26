package studio.boloto.vatracolonies.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.world.capabilities.entitypatch.CustomHumanoidMobPatch;
import yesman.epicfight.world.capabilities.entitypatch.Faction;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;

/**
 * Epic Fight 20.9.7 can create a soldier without its list of attacks, and then crashes the game reading it (seen when
 * Recruits swapped a village's iron golem for a guard). Such a soldier gets Epic Fight's normal attacks instead.
 */
@Mixin(value = CustomHumanoidMobPatch.class, remap = false)
public abstract class CustomHumanoidMobPatchMixin extends HumanoidMobPatch<net.minecraft.world.entity.PathfinderMob> {
    protected CustomHumanoidMobPatchMixin(Faction faction) {
        super(faction);
    }

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void vatra$neverWithoutAttacks(CallbackInfo info) {
        if (weaponAttackMotions == null) setWeaponMotions();
    }
}
