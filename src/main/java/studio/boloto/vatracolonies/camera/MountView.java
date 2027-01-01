package studio.boloto.vatracolonies.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.flight.FlightView;
import studio.boloto.vatracolonies.flight.FlyingBody;

/** In third person on a mount the camera looks at the animal, not at its rider, from as far away as it takes to see all of it. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class MountView {
    private static float far, farO, over, overO, rise, riseO; // the distance, how much of it applies, and the height it looks at above the mount's feet

    private MountView() {}

    public static boolean on() {
        return mount() != null;
    }

    private static LivingEntity mount() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && CameraConfig.fill() > 0 && Minecraft.getInstance().getCameraEntity() == player && player.getVehicle() instanceof LivingEntity mount ? mount : null;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        farO = far;
        overO = over;
        riseO = rise;
        LivingEntity mount = mount();
        if (mount == null) {
            over = Math.max(0, over - .12F);
            return;
        }
        boolean fresh = over == 0;
        over = Math.min(1, over + .08F);
        Minecraft game = Minecraft.getInstance();
        float wide = mount.getBbWidth() * .75F, along = Math.max(mount.getBbWidth() * 1.15F, mount.getBbHeight() * .7F), high = mount.getBbHeight() * .5F + .65F, middle = high, back = 1, tail = 0;
        if (mount instanceof FlyingBody body) {
            var motion = body.vatra$flight().motion;
            float air = motion.air.now, reach = Math.max(motion.reach, mount.getBbWidth());
            wide = Mth.lerp(air, reach * .55F, reach);
            along = Math.max(along, reach * .8F);
            high = Mth.lerp(air, Math.max(high, reach * .34F), reach * (.43F + .24F * motion.brace.now + .05F * Math.min(1, motion.effort.now)));
            middle = Mth.lerp(air, mount.getBbHeight() * .5F + .5F, mount.getBbHeight() * .55F);
            tail = reach * motion.tail;
            back = 1 + .12F * motion.surge.now;
        }
        float round = Mth.wrapDegrees(game.gameRenderer.getMainCamera().getYRot() - mount.yBodyRot) * Mth.DEG_TO_RAD;
        float across = Math.abs(Mth.cos(round)) * wide + Math.abs(Mth.sin(round)) * along;
        double up = Math.tan(Math.toRadians(game.options.fov().get() * (1 + FlightView.wide() * .8F) / 2.0)) /* speed widens the view: come closer, or the animal shrinks */, side = up * game.getWindow().getWidth() / Math.max(1, game.getWindow().getHeight());
        float wanted = (float) Math.max(4, Math.max(across / side, high / up) / CameraConfig.fill()) * back;
        float behind = Math.abs(Mth.wrapDegrees(round * Mth.RAD_TO_DEG)) < 60 ? 1 : 0; // a long tail would swing into the camera
        wanted = Math.max(wanted, tail * 1.3F * behind);
        middle += wanted * (tail > 0 ? .11F + .05F * behind : .05F);
        if (fresh) far = farO = 4;
        far += (wanted - far) * (wanted < far ? .25F : .14F);
        rise = fresh ? riseO = middle : rise + (middle - rise) * .14F;
    }

    /** What the camera looks at: from the rider's eyes to the middle of the animal. */
    public static Vec3 focus(Vec3 eyes, float part) {
        LivingEntity mount = mount();
        float much = Mth.lerp(part, overO, over);
        if (mount == null || much == 0) return null;
        much = much * much * (3 - 2 * much);
        return eyes.lerp(mount.getPosition(part).add(0, Mth.lerp(part, riseO, rise), 0), much);
    }

    public static double distance(double normal, float part) {
        float much = Mth.lerp(part, overO, over);
        if (much == 0) return normal;
        return Mth.lerp(much * much * (3 - 2 * much), normal, Math.max(normal, Mth.lerp(part, farO, far)));
    }
}
