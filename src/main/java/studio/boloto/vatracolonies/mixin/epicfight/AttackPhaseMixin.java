package studio.boloto.vatracolonies.mixin.epicfight;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.skills.Skills;
import studio.boloto.vatracolonies.skills.Weapons;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Long Shaft: spears reach half a block further. Epic Fight checks the weapon's real shape instead of a distance, so
 * check a second time with everyone close by moved half a block towards the player.
 */
@Mixin(value = AttackAnimation.Phase.class, remap = false)
public class AttackPhaseMixin {
    @Unique
    private static boolean vatra$checkingAgain;

    @Inject(method = "getCollidingEntities", at = @At("RETURN"), cancellable = true, remap = false)
    private void vatra$longShaft(LivingEntityPatch<?> patch, AttackAnimation animation, float before, float now, float speed,
                                 CallbackInfoReturnable<List<Entity>> result) {
        if (vatra$checkingAgain || !(patch.getOriginal() instanceof ServerPlayer player)
                || !Skills.has(player, Skills.kozak("long_shaft")) || Weapons.of(player.getMainHandItem()) != Weapons.SPEAR) return;
        Map<Entity, AABB> moved = new HashMap<>();
        vatra$checkingAgain = true;
        try {
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(9), e -> e != player)) {
                Vec3 step = player.position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(.5);
                moved.put(target, target.getBoundingBox());
                target.setBoundingBox(target.getBoundingBox().move(step));
            }
            List<Entity> all = new ArrayList<>(result.getReturnValue());
            for (Entity hit : ((AttackAnimation.Phase) (Object) this).getCollidingEntities(patch, animation, before, now, speed)) {
                if (!all.contains(hit)) all.add(hit);
            }
            result.setReturnValue(all);
        } finally {
            moved.forEach(Entity::setBoundingBox);
            vatra$checkingAgain = false;
        }
    }
}
