package studio.boloto.vatracolonies.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.camera.FreeCamera;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.events.engine.RenderEngine;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;

/**
 * While aiming a bow or crossbow Epic Fight moves the camera over the character's shoulder, by the way the character faces. With our camera
 * the character turns to what the camera sees, so looking down each turned the other round and round. The shoulder now follows the camera.
 */
@Mixin(value = RenderEngine.class, remap = false)
public class AimingCameraMixin {
    @Redirect(method = "setRangedWeaponThirdPerson", at = @At(value = "INVOKE", target = "Lyesman/epicfight/client/world/capabilites/entitypatch/player/LocalPlayerPatch;getMatrix(F)Lyesman/epicfight/api/utils/math/OpenMatrix4f;"), remap = false)
    private OpenMatrix4f vatra$shoulder(LocalPlayerPatch patch, float part) {
        if (!FreeCamera.on()) return patch.getMatrix(part);
        float yaw = FreeCamera.yaw(patch.getOriginal(), 0), pitch = FreeCamera.pitch(patch.getOriginal(), 0);
        return MathUtils.getModelMatrixIntegral(0, 0, 0, 0, 0, 0, pitch, pitch, yaw, yaw, part, 1, 1, 1);
    }
}
