package studio.boloto.vatracolonies.fighters;

import com.minecolonies.api.entity.mobs.RaiderMobUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.Faction;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories;
import yesman.epicfight.world.damagesource.StunType;

/** A raider in Epic Fight. MineColonies decides where they go and when they attack; this decides how the attack looks and hits. */
public class RaiderPatch extends HumanoidMobPatch<PathfinderMob> {
    private int next;

    public RaiderPatch() {
        super(Faction.ILLAGER);
    }

    @Override
    public void initAnimator(Animator animator) {
        commonAggresiveMobAnimatorInit(animator);
    }

    @Override
    public void updateMotion(boolean considerInaction) {
        commonAggressiveRangedMobUpdateMotion(considerInaction);
    }

    @Override
    public void setAIAsInfantry(boolean ranged) {} // MineColonies' own

    @Override
    public StaticAnimation getHitAnimation(StunType stun) {
        return switch (stun) {
            case LONG -> Animations.BIPED_HIT_LONG;
            case SHORT, HOLD -> Animations.BIPED_HIT_SHORT;
            case KNOCKDOWN -> Animations.BIPED_KNOCKDOWN;
            case NEUTRALIZE -> Animations.BIPED_COMMON_NEUTRALIZED;
            case FALL -> Animations.BIPED_LANDING;
            default -> null;
        };
    }

    private StaticAnimation[] moves() {
        CapabilityItem weapon = getHoldingItemCapability(InteractionHand.MAIN_HAND);
        if (weapon.getWeaponCategory() instanceof WeaponCategories category) {
            switch (category) {
                case GREATSWORD: return new StaticAnimation[]{Animations.BIPED_MOB_GREATSWORD};
                case LONGSWORD: return new StaticAnimation[]{Animations.BIPED_MOB_LONGSWORD1, Animations.BIPED_MOB_LONGSWORD2};
                case SPEAR: case TRIDENT: return new StaticAnimation[]{Animations.BIPED_MOB_SPEAR_ONEHAND};
                case DAGGER: return new StaticAnimation[]{Animations.BIPED_MOB_DAGGER_ONEHAND1, Animations.BIPED_MOB_DAGGER_ONEHAND2, Animations.BIPED_MOB_DAGGER_ONEHAND3};
                default:
            }
        }
        return new StaticAnimation[]{Animations.BIPED_MOB_ONEHAND1, Animations.BIPED_MOB_ONEHAND2};
    }

    /** MineColonies wants this raider to hit the target. True if a move does it instead, or if they can't right now. */
    public static boolean strike(LivingEntity raider, LivingEntity target) {
        RaiderPatch patch = EpicFightCapabilities.getEntityPatch(raider, RaiderPatch.class);
        if (patch == null) return false;
        if (patch.getEntityState().inaction()) return true; // staggered, or still swinging
        PathfinderMob mob = patch.getOriginal();
        if (mob.getTarget() != target) patch.setAttakTargetSync(target);
        // the raid's difficulty is in MineColonies' own damage value: make the weapon's total match it
        AttributeInstance damage = mob.getAttribute(Attributes.ATTACK_DAMAGE), raid = mob.getAttribute(RaiderMobUtils.MOB_ATTACK_DAMAGE.get());
        if (damage != null && raid != null) damage.setBaseValue(Math.max(0, damage.getBaseValue() + raid.getValue() - damage.getValue()));
        patch.rotateTo(target, 180, true);
        StaticAnimation[] moves = patch.moves();
        patch.playAnimationSynchronized(moves[patch.next++ % moves.length], 0);
        return true;
    }
}
