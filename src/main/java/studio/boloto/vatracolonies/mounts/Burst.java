package studio.boloto.vatracolonies.mounts;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import studio.boloto.vatracolonies.flight.FlightConfig;
import studio.boloto.vatracolonies.flight.FlightView;
import studio.boloto.vatracolonies.flight.FlyingBody;

/** What everybody near sees and hears when a mount's burst begins. Only on the client. */
public final class Burst {
    private Burst() {}

    static void begin(LivingEntity mount, int ticks) {
        if (!(mount.level() instanceof ClientLevel level)) return;
        if (mount instanceof FlyingBody body && FlightConfig.airborne(mount)) {
            body.vatra$flight().motion.burst(ticks);
            return;
        }
        float size = Mth.clamp(mount.getBbWidth(), .6F, 5);
        level.playLocalSound(mount.getX(), mount.getY(), mount.getZ(), mount instanceof AbstractHorse ? SoundEvents.HORSE_GALLOP : SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 1, 1.25F - size * .1F, false);
        if (mount instanceof AbstractHorse) level.playLocalSound(mount.getX(), mount.getY() + 1, mount.getZ(), SoundEvents.HORSE_BREATHE, SoundSource.NEUTRAL, .9F, 1.1F, false);
        // earth thrown up behind the hind legs
        BlockPos under = mount.getOnPos();
        BlockState ground = level.getBlockState(under);
        float yaw = mount.getYRot() * Mth.DEG_TO_RAD, back = mount.getBbWidth() * .8F;
        double x = mount.getX() + Mth.sin(yaw) * back, z = mount.getZ() - Mth.cos(yaw) * back;
        for (int i = 0; i < 14 + size * 8; i++) {
            double side = mount.getRandom().nextGaussian() * size * .25, push = .08 + mount.getRandom().nextFloat() * .16;
            boolean earth = i % 3 != 0 && ground.getRenderShape() != RenderShape.INVISIBLE;
            level.addParticle(earth ? new BlockParticleOption(ParticleTypes.BLOCK, ground) : ParticleTypes.POOF, x + Mth.cos(yaw) * side, mount.getY() + .1, z + Mth.sin(yaw) * side,
                    Mth.sin(yaw) * push, .05 + mount.getRandom().nextFloat() * .12, -Mth.cos(yaw) * push);
        }
        FlightView.kick(mount, .35F, ticks);
    }
}
