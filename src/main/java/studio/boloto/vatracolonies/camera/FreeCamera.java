package studio.boloto.vatracolonies.camera;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Third person with a camera that goes all the way round the character. The mouse turns only the camera; the character turns
 * where they walk. Before an attack, a block or a click they face what the crosshair points at, so Epic Fight's attacks go
 * where the player looks. Its rolls already use the camera's direction and the keys. A drawn bow or loaded
 * crossbow keeps them facing the crosshair. On a horse the horse is steered the same way. While it locks on to a target, on other
 * mounts and while gliding, the normal camera takes over from the same spot.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class FreeCamera {
    private static final double FAR = 64;
    private static final long SLIDE = 260_000_000L; // nanoseconds

    private static float yaw, pitch, standYaw;
    private static boolean wasOn, walking, started;
    private static int face;
    private static long slideStart;
    private static boolean slideOut;
    private static float keptYaw, keptYawO, keptPitch, keptPitchO;
    private static boolean swapped;

    private FreeCamera() {}

    public static boolean on() {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        return player != null && CameraConfig.on(CameraConfig.free) && game.options.getCameraType() == CameraType.THIRD_PERSON_BACK
                && game.getCameraEntity() == player && !player.isSpectator() && (!player.isPassenger() || riding(player)) && !player.isFallFlying()
                && !player.isSleeping() && player.isAlive() && !(ModList.get().isLoaded("epicfight") && FightInput.lockedOn());
    }

    /** Horses, donkeys and camels turn with their rider; everything else that carries players steers in its own way. */
    private static boolean riding(LocalPlayer player) {
        return player.getVehicle() instanceof AbstractHorse horse && horse.getControllingPassenger() == player;
    }

    private static boolean aiming(LocalPlayer player) {
        return player.isUsingItem() || loaded(player.getMainHandItem()) || loaded(player.getOffhandItem());
    }

    private static boolean loaded(ItemStack stack) {
        return stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack);
    }

    /** Mouse movement, in the game's own units. True if the camera took it. */
    public static boolean turn(Entity entity, double x, double y) {
        if (entity != Minecraft.getInstance().player || !on()) return false;
        start();
        yaw += (float) x * .15F;
        pitch = Mth.clamp(pitch + (float) y * .15F, -89, 89);
        return true;
    }

    public static float yaw(Entity entity, float normal) {
        if (!mine(entity)) return normal;
        start();
        return yaw;
    }

    public static float pitch(Entity entity, float normal) {
        return mine(entity) ? pitch : normal;
    }

    private static boolean mine(Entity entity) {
        return entity == Minecraft.getInstance().player && on();
    }

    /** Take over from wherever the camera is now, so nothing jumps. */
    private static void start() {
        if (wasOn) return;
        wasOn = true;
        Minecraft game = Minecraft.getInstance();
        Camera camera = game.gameRenderer.getMainCamera();
        boolean fresh = !camera.isInitialized();
        if (!fresh && camera.getEntity() != game.player && started) { // back from the RTS camera: look the way they did before it
            standYaw = game.player.getYRot();
            face = 0;
            return;
        }
        started = true;
        yaw = fresh ? game.player.getYRot() : camera.getYRot();
        pitch = Mth.clamp(fresh ? game.player.getXRot() : camera.getXRot(), -89, 89);
        standYaw = game.player.getYRot();
        face = 0;
    }

    // ---- walking

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWalk(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || !on()) {
            wasOn = wasOn && on();
            return;
        }
        start();
        if (face > 0) {
            face--;
            standYaw = player.getYRot();
            walking = false;
            return;
        }
        Input input = event.getInput();
        float forward = input.forwardImpulse, left = input.leftImpulse, most = Math.max(Math.abs(forward), Math.abs(left));
        if (most < 1.0E-4F) {
            if (walking) standYaw = player.getYRot();
            walking = false;
            if (riding(player)) return; // the horse stands still while its rider looks around
            float along = Mth.wrapDegrees(yaw - standYaw), limit = CameraConfig.followYaw.get();
            // look along with the camera, but not at someone standing behind their back
            steer(player, standYaw + (Math.abs(along) > 110 ? 0 : Mth.clamp(along, -limit, limit)), .3F);
            tilt(player, Math.abs(along) > 110 ? 0 : pitch * .6F, .3F);
            return;
        }
        walking = true;
        float speed = Math.min(most, Mth.sqrt(forward * forward + left * left));
        float wanted = yaw - (float) Math.toDegrees(Math.atan2(left, forward));
        boolean horse = riding(player);
        steer(player, wanted, CameraConfig.turnSpeed.get() / (horse ? 200F : 100F));
        tilt(player, player.isSwimming() || player.getAbilities().flying ? pitch : pitch * .65F, .65F);
        if (horse || player.isSprinting() || Minecraft.getInstance().options.keySprint.isDown()) {
            input.forwardImpulse = speed; // run in a small curve: sideways or backwards would end the sprint
            input.leftImpulse = 0;
        } else {
            float off = (wanted - player.getYRot()) * Mth.DEG_TO_RAD;
            input.forwardImpulse = speed * Mth.cos(off);
            input.leftImpulse = -speed * Mth.sin(off);
        }
    }

    private static void steer(LocalPlayer player, float wanted, float part) {
        float way = Mth.wrapDegrees(wanted - player.getYRot());
        player.setYRot(player.getYRot() + (Math.abs(way) < 2 ? way : way * part));
    }

    private static void tilt(LocalPlayer player, float wanted, float part) {
        player.setXRot(player.getXRot() + (wanted - player.getXRot()) * part);
    }

    // ---- facing what the crosshair points at

    /** The turn from the character's eyes to what is under the crosshair: {yaw, pitch}. */
    private static float[] aim(LocalPlayer player) {
        Minecraft game = Minecraft.getInstance();
        Vec3 eye = player.getEyePosition(), from = game.gameRenderer.getMainCamera().getPosition(), look = Vec3.directionFromRotation(pitch, yaw);
        // nothing between the camera and the character counts
        Vec3 near = from.add(look.scale(Math.max(0, eye.subtract(from).dot(look)))), far = from.add(look.scale(FAR));
        HitResult block = player.level().clip(new ClipContext(near, far, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 point = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(player, near, point, new AABB(near, point).inflate(1), e -> !e.isSpectator() && e.isPickable(), near.distanceToSqr(point));
        if (entity != null) point = entity.getLocation();
        Vec3 way = point.subtract(eye);
        if (way.lengthSqr() < 1) return new float[]{yaw, pitch};
        // straight up or down there's hardly a direction to turn to, and the smallest movement would swing it round: keep the camera's
        float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - yaw), sure = Mth.clamp(((float) way.horizontalDistance() - .3F) / .7F, 0, 1);
        return new float[]{yaw + turn * sure, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()))};
    }

    private static void faceNow(LocalPlayer player) {
        float[] to = aim(player);
        float turn = Mth.wrapDegrees(to[0] - player.getYRot()), tilt = to[1] - player.getXRot();
        player.setYRot(player.getYRot() + turn);
        player.setXRot(player.getXRot() + tilt);
        player.yRotO += turn;
        player.xRotO += tilt;
    }

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START && face > 0 && wasOn && on()) faceNow(Minecraft.getInstance().player);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        wasOn = wasOn && on();
        Minecraft game = Minecraft.getInstance();
        if (wasOn && game.screen == null && (game.options.keyAttack.isDown() || game.options.keyUse.isDown() || aiming(game.player))) face();
    }

    private static void face() {
        start();
        face = CameraConfig.faceTicks.get();
        faceNow(Minecraft.getInstance().player);
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(InputConstants.getKey(event.getKey(), event.getScanCode()));
    }

    private static void pressed(InputConstants.Key key) {
        Minecraft game = Minecraft.getInstance();
        if (game.screen != null || !on()) return;
        for (KeyMapping mapping : new KeyMapping[]{game.options.keyAttack, game.options.keyUse, game.options.keyPickItem, game.options.keyDrop}) {
            if (mapping.getKey().equals(key)) {
                face();
                return;
            }
        }
        if (ModList.get().isLoaded("epicfight") && FightInput.isAttack(key)) face();
    }

    /** The game looks along the character's eyes for what is under the crosshair: turn them there while it does. */
    public static void beforePick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || face > 0 || !wasOn || !on()) return;
        keptYaw = player.getYRot();
        keptYawO = player.yRotO;
        keptPitch = player.getXRot();
        keptPitchO = player.xRotO;
        float[] to = aim(player);
        player.setYRot(to[0]);
        player.setXRot(to[1]);
        player.yRotO = to[0];
        player.xRotO = to[1];
        swapped = true;
    }

    public static void afterPick() {
        if (!swapped) return;
        swapped = false;
        LocalPlayer player = Minecraft.getInstance().player;
        player.setYRot(keptYaw);
        player.setXRot(keptPitch);
        player.yRotO = keptYawO;
        player.xRotO = keptPitchO;
    }

    /** Third person has no crosshair in the normal game, but here it says what gets hit or built on. */
    public static boolean crosshair() {
        return on();
    }

    // ---- changing between first and third person

    /** The view key. Returns the view to use. */
    public static CameraType change(CameraType from, CameraType to) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || game.level == null) return to;
        if (to == CameraType.THIRD_PERSON_FRONT && CameraConfig.on(CameraConfig.free) && CameraConfig.on(CameraConfig.skipFront)) to = CameraType.FIRST_PERSON;
        if (to == CameraType.FIRST_PERSON && wasOn && on()) { // keep looking the same way
            LocalPlayer player = game.player;
            float turn = Mth.wrapDegrees(yaw - player.getYRot());
            player.setYRot(player.getYRot() + turn);
            player.yRotO = player.getYRot();
            player.setXRot(pitch);
            player.xRotO = pitch;
            wasOn = false;
        }
        if (CameraConfig.on(CameraConfig.smooth) && from != to && from != CameraType.THIRD_PERSON_FRONT && to != CameraType.THIRD_PERSON_FRONT) {
            slideOut = to == CameraType.THIRD_PERSON_BACK;
            slideStart = System.nanoTime();
        }
        return to;
    }

    private static float slide() {
        float part = (System.nanoTime() - slideStart) / (float) SLIDE;
        return part >= 1 || part < 0 ? 1 : part * part * (3 - 2 * part);
    }

    private static boolean slidingIn() {
        return !slideOut && slideStart != 0 && slide() < .9F;
    }

    /** Still outside the head while sliding back into it. */
    public static boolean outside(boolean normal) {
        return normal || slidingIn() && Minecraft.getInstance().getCameraEntity() == Minecraft.getInstance().player;
    }

    public static double distance(double normal) {
        if (slideStart == 0) return normal;
        return slideOut ? normal * Math.max(.08, slide()) : slidingIn() ? normal * (1 - slide()) : normal;
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (slidingIn()) event.setCanceled(true);
    }
}
