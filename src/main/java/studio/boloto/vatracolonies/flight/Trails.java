package studio.boloto.vatracolonies.flight;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.TabulaModel;
import com.github.alexthe666.iceandfire.client.model.ModelAmphithere;
import com.github.alexthe666.iceandfire.client.model.ModelHippogryph;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.misc.IafSoundRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import studio.boloto.vatracolonies.VatraColonies;

/** Ribbons of air off the wing tips, wind rushing past in a dive, and what a wing beat stirs up. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class Trails {
    private static final ResourceLocation PICTURE = new ResourceLocation(VatraColonies.MOD_ID, "textures/entity/wing_trail.png");
    /** Adds light, with shaders and without. The picture and the colour carry how much, because the game itself ignores how see-through it is. */
    private static final RenderType AIR = RenderType.eyes(PICTURE);
    private static final float LIFE = 22; // ticks
    private static final List<Tip> TIPS = new ArrayList<>();
    private static final List<Gust> GUSTS = new ArrayList<>();
    private static ClientLevel where;

    private Trails() {}

    private record Spot(double x, double y, double z, double time, float strength) {}

    /** One wing tip and where it was. */
    public static final class Tip {
        private final Deque<Spot> spots = new ArrayDeque<>();
        private float width;
        private double fresh;

        Tip(float width) {
            this.width = width;
        }
    }

    /** A line of wind that the rider rushes past. */
    private record Gust(Vec3 from, Vec3 way, double time) {}

    private static double now(float part) {
        return where == null ? 0 : where.getGameTime() + part;
    }

    // ---------------- where the tips are ----------------

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void onLayers(EntityRenderersEvent.AddLayers event) {
            for (String name : new String[]{"fire_dragon", "ice_dragon", "lightning_dragon", "hippogryph", "amphithere"}) {
                EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("iceandfire", name));
                if (type == null || type == EntityType.PIG) continue;
                LivingEntityRenderer renderer = event.getRenderer((EntityType) type);
                if (renderer != null) renderer.addLayer(new Follow(renderer));
            }
        }
    }

    /** Draws nothing: it runs right after the body is drawn, when the wings are where they are in this picture. */
    private static final class Follow<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        Follow(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T mount, float swing, float amount, float part, float age, float yaw, float pitch) {
            if (!(mount instanceof FlyingBody body) || FlightConfig.trails() == 0 || !FlightConfig.on()) return;
            Motion m = body.vatra$flight().motion;
            float strength = m.vapour();
            boolean mine = Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() == mount;
            if (m.left == null && strength == 0 && !mine) return;
            AdvancedModelBox left, right;
            if (getParentModel() instanceof TabulaModel model) {
                left = model.getCube("fingerL1.2");
                right = model.getCube("fingerR1.2");
                if (right == null) right = model.getCube("fingerR.2"); // that is its name in the fire dragon
            } else if (getParentModel() instanceof ModelHippogryph model) {
                left = model.FingerL1;
                right = model.FingerR1;
            } else if (getParentModel() instanceof ModelAmphithere model) {
                left = model.FingerL1;
                right = model.FingerR1;
            } else return;
            if (mine) m.reached(reach(left, pose, new Matrix4f(m.origin).invert()));
            if (m.left == null && strength == 0) return;
            if (where != mount.level()) {
                TIPS.clear();
                GUSTS.clear();
                where = (ClientLevel) mount.level();
            }
            if (m.left == null) {
                float width = .13F;
                m.left = new Tip(width);
                m.right = new Tip(width);
            }
            Matrix4f home = new Matrix4f(m.origin).invert();
            double x = Mth.lerp(part, mount.xo, mount.getX()), y = Mth.lerp(part, mount.yo, mount.getY()), z = Mth.lerp(part, mount.zo, mount.getZ());
            follow(m.left, left, pose, home, x, y, z, part, strength);
            follow(m.right, right, pose, home, x, y, z, part, strength);
        }

        /** From the mount's feet to the tip of its wing, in blocks. The camera stands back by it. */
        private static float reach(AdvancedModelBox box, PoseStack pose, Matrix4f home) {
            if (box == null || box.cubeList.isEmpty()) return 0;
            return home.transformPosition(tip(box, pose)).length();
        }

        private static Vector3f tip(AdvancedModelBox box, PoseStack pose) {
            List<AdvancedModelBox> chain = new ArrayList<>();
            for (AdvancedModelBox b = box; b != null; b = b.getParent()) chain.add(b);
            pose.pushPose();
            for (int i = chain.size() - 1; i >= 0; i--) chain.get(i).translateAndRotate(pose);
            var end = box.cubeList.get(0);
            Vector3f at = pose.last().pose().transformPosition(new Vector3f((end.posX1 + end.posX2) / 32, end.posY2 / 16, (end.posZ1 + end.posZ2) / 32));
            pose.popPose();
            return at;
        }

        private static void follow(Tip tip, AdvancedModelBox box, PoseStack pose, Matrix4f home, double x, double y, double z, float part, float strength) {
            if (box == null || box.cubeList.isEmpty()) return;
            double time = now(part);
            Spot last = tip.spots.peekLast();
            if (last != null && time - last.time < .34) return;
            Vector3f at = tip(box, pose);
            home.transformPosition(at);
            tip.width = Math.max(tip.width, Mth.clamp(at.length() * .032F, .13F, 1.1F)); // a grown dragon's wings are ten times a hippogryph's
            if (last != null && new Vec3(last.x, last.y, last.z).distanceToSqr(x + at.x, y + at.y, z + at.z) > 100) tip.spots.clear();
            tip.spots.addLast(new Spot(x + at.x, y + at.y, z + at.z, time, strength));
            tip.fresh = time;
            if (!TIPS.contains(tip)) TIPS.add(tip);
        }
    }

    // ---------------- drawing ----------------

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || TIPS.isEmpty() && GUSTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != where) {
            TIPS.clear();
            GUSTS.clear();
            return;
        }
        double time = now(event.getPartialTick());
        Vec3 eye = event.getCamera().getPosition();
        float much = FlightConfig.trails();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(AIR);
        PoseStack.Pose pose = event.getPoseStack().last();
        for (Iterator<Tip> it = TIPS.iterator(); it.hasNext(); ) {
            Tip tip = it.next();
            while (!tip.spots.isEmpty() && time - tip.spots.peekFirst().time > LIFE) tip.spots.removeFirst();
            if (tip.spots.isEmpty()) {
                it.remove();
                continue;
            }
            List<Spot> spots = List.copyOf(tip.spots);
            int n = spots.size();
            if (n < 3) continue;
            List<Vec3> line = new ArrayList<>(n);
            float[] wide = new float[n], clear = new float[n];
            for (int i = 0; i < n; i++) {
                Spot s = spots.get(i);
                float age = (float) Mth.clamp((time - s.time) / LIFE, 0, 1);
                line.add(new Vec3(s.x - eye.x, s.y - eye.y, s.z - eye.z));
                wide[i] = tip.width * (.4F + 1.6F * age) * Mth.sqrt(1 - age);
                clear[i] = Math.min(1, s.strength * much) * .85F * (1 - age) * (1 - .4F * age);
            }
            for (int turn = 0; turn < 2 && line.size() < 200; turn++) { // round the corners
                List<Vec3> round = new ArrayList<>(line.size() * 2);
                float[] wider = new float[line.size() * 2], clearer = new float[line.size() * 2];
                round.add(line.get(0));
                wider[0] = wide[0];
                clearer[0] = clear[0];
                for (int i = 0; i + 1 < line.size(); i++) for (float at = .25F; at < 1; at += .5F) {
                    wider[round.size()] = Mth.lerp(at, wide[i], wide[i + 1]);
                    clearer[round.size()] = Mth.lerp(at, clear[i], clear[i + 1]);
                    round.add(line.get(i).lerp(line.get(i + 1), at));
                }
                wider[round.size()] = wide[line.size() - 1];
                clearer[round.size()] = clear[line.size() - 1];
                round.add(line.get(line.size() - 1));
                line = round;
                wide = wider;
                clear = clearer;
            }
            n = line.size();
            float day = day(eye.add(line.get(n - 1)));
            for (int i = 0; i < n; i++) clear[i] = Math.min(1, clear[i] * day);
            ribbon(out, pose, line, wide, clear);
        }
        for (Iterator<Gust> it = GUSTS.iterator(); it.hasNext(); ) {
            Gust gust = it.next();
            float age = (float) (time - gust.time) / 7;
            if (age >= 1 || age < 0) {
                it.remove();
                continue;
            }
            float show = Mth.sin(age * Mth.PI) * .32F * Math.min(1, much);
            Vec3 a = gust.from.subtract(eye), b = a.add(gust.way);
            ribbon(out, pose, List.of(a, a.lerp(b, .5), b), new float[]{.004F, .02F, .004F}, new float[]{0, show * day(gust.from), 0});
        }
        buffers.endBatch(AIR);
    }

    /** Air is as bright as the sky: at night the ribbons only just show. */
    private static float day(Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        int sky = where.hasChunkAt(pos) ? where.getBrightness(LightLayer.SKY, pos) : 15, lamp = where.hasChunkAt(pos) ? where.getBrightness(LightLayer.BLOCK, pos) : 0;
        return Math.max(.16F + .84F * where.getSkyDarken(1) * sky / 15F, lamp / 15F * .7F);
    }

    /** Always shows its wide side to the camera. */
    private static void ribbon(VertexConsumer out, PoseStack.Pose pose, List<Vec3> line, float[] wide, float[] clear) {
        Vec3 a0 = null, b0 = null;
        for (int i = 0; i < line.size(); i++) {
            Vec3 at = line.get(i), along = line.get(Math.min(i + 1, line.size() - 1)).subtract(line.get(Math.max(i - 1, 0)));
            Vec3 side = along.cross(at);
            side = side.lengthSqr() < 1e-8 ? new Vec3(0, 1, 0) : side.normalize();
            Vec3 a = at.add(side.scale(wide[i])), b = at.subtract(side.scale(wide[i]));
            if (a0 != null && (clear[i] > .01F || clear[i - 1] > .01F)) {
                corner(out, pose, a0, 0, clear[i - 1]);
                corner(out, pose, b0, 1, clear[i - 1]);
                corner(out, pose, b, 1, clear[i]);
                corner(out, pose, a, 0, clear[i]);
            }
            a0 = a;
            b0 = b;
        }
    }

    private static void corner(VertexConsumer out, PoseStack.Pose pose, Vec3 at, float v, float clear) {
        out.vertex(pose.pose(), (float) at.x, (float) at.y, (float) at.z).color(clear, clear, Math.min(1, clear * 1.05F), Math.min(1, clear * 1.6F)).uv(.5F, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 1, 0).endVertex();
    }

    // ---------------- wind and wing beats ----------------

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused() || mc.player == null || FlightConfig.trails() == 0) return;
        if (!(mc.player.getVehicle() instanceof FlyingBody body) || !(mc.player.getVehicle() instanceof LivingEntity mount) || !Flights.ours(mount)) return;
        Motion m = body.vatra$flight().motion;
        float rush = Math.max(Mth.clamp((m.pace.now - 1.15F) / .7F, 0, 1), m.surge.now);
        if (rush == 0) return;
        if (where != mount.level()) {
            TIPS.clear();
            GUSTS.clear();
            where = (ClientLevel) mount.level();
        }
        RandomSource random = mount.getRandom();
        Vec3 way = new Vec3(mount.getX() - mount.xo, mount.getY() - mount.yo, mount.getZ() - mount.zo);
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        for (int i = 0; i < 3 && GUSTS.size() < 40; i++) {
            if (random.nextFloat() > rush) continue;
            Vec3 off = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).cross(way.normalize()).normalize().scale(3 + random.nextFloat() * 6);
            GUSTS.add(new Gust(eye.add(off).add(way.scale(4 + random.nextFloat() * 8)), way.scale(1.2 + random.nextFloat()), now(0)));
        }
    }

    /** One of a burst's huge beats: a clap of air, a ring of cloud that stays behind, and wind past the rider. */
    static void blast(LivingEntity mount, float size, boolean first) {
        if (!(mount.level() instanceof ClientLevel level)) return;
        if (where != level) {
            TIPS.clear();
            GUSTS.clear();
            where = level;
        }
        RandomSource random = mount.getRandom();
        boolean dragon = mount instanceof EntityDragonBase;
        double x = mount.getX(), y = mount.getY() + mount.getBbHeight() * .5, z = mount.getZ();
        level.playLocalSound(x, y, z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 2 + size * .5F, (first ? .62F : .78F) - size * .04F, false);
        if (dragon) level.playLocalSound(x, y, z, IafSoundRegistry.DRAGON_FLIGHT, SoundSource.NEUTRAL, 2, .7F, false);
        if (first) level.playLocalSound(x, y, z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.4F, .5F, false);
        Vec3 way = Vec3.directionFromRotation(mount.getXRot(), mount.getYRot()), side = way.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < .01 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 over = side.cross(way);
        int many = (int) ((first ? 26 : 14) + size * 8);
        for (int i = 0; i < many; i++) {
            double turn = Math.PI * 2 * (i + random.nextFloat() * .6) / many, ring = mount.getBbWidth() * .5 + .6;
            Vec3 out = side.scale(Math.cos(turn)).add(over.scale(Math.sin(turn)));
            double push = (first ? .32 : .2) * (1 + size * .14);
            level.addParticle(ParticleTypes.CLOUD, x + out.x * ring, y + out.y * ring, z + out.z * ring, out.x * push - way.x * .12, out.y * push - way.y * .12, out.z * push - way.z * .12);
        }
        beat(mount, 1, size);
    }

    /** A wing beat starts: the sound, and near the ground dust or spray. */
    static void beat(LivingEntity mount, float effort, float size) {
        if (!(mount.level() instanceof ClientLevel level)) return;
        RandomSource random = mount.getRandom();
        boolean dragon = mount instanceof EntityDragonBase;
        level.playLocalSound(mount.getX(), mount.getY() + 1, mount.getZ(), dragon ? IafSoundRegistry.DRAGON_FLIGHT : SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL,
                (dragon ? 1.2F + size * .6F : .7F) * (.35F + .65F * effort), (dragon ? 1.25F - size * .08F : 1.15F) + random.nextFloat() * .12F, false);
        BlockPos.MutableBlockPos at = mount.blockPosition().mutable();
        int far = 2 + Math.round(size * 1.4F);
        for (int i = 0; i <= far; i++, at.move(0, -1, 0)) {
            BlockState ground = level.getBlockState(at);
            boolean wet = !ground.getFluidState().isEmpty();
            if (!wet && ground.getCollisionShape(level, at).isEmpty()) continue;
            double y = at.getY() + (wet ? .95 : 1.05), reach = 1 + size;
            for (int k = 0; k < 10 + size * 8; k++) {
                float turn = random.nextFloat() * Mth.TWO_PI, cos = Mth.cos(turn), sin = Mth.sin(turn);
                double push = (.18 + random.nextFloat() * .2) * (1 - i / (far + 1.0));
                double x = mount.getX() + cos * reach * (.5 + random.nextFloat() * .6), z = mount.getZ() + sin * reach * (.5 + random.nextFloat() * .6);
                level.addParticle(wet ? ParticleTypes.SPLASH : k % 3 == 0 ? new BlockParticleOption(ParticleTypes.BLOCK, ground) : ParticleTypes.POOF, x, y, z, cos * push, .03, sin * push);
            }
            return;
        }
    }
}
