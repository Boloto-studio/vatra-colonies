package studio.boloto.vatracolonies.menu;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * Turns the blocks into two buffers on the graphics card, once: how they look in moonlight, and what the fire adds. It reads the blocks'
 * finished models and never uses the game's block renderer, so Embeddium's and Oculus' changes to that don't matter.
 * Blocks drawn by code instead of a model (chests, beds, signs, banners) are left out.
 */
final class SceneMesh implements AutoCloseable {
    private static final Logger LOG = LogUtils.getLogger();
    /** Position and texture position of one corner. */
    private static final int CORNER = 5;

    final CampLight light;
    /** Fire pictures taken out of the campfires' models: they are animated, and the game doesn't animate them without a world. */
    final List<float[]> flames = new ArrayList<>();
    ResourceLocation flameTexture;
    private VertexBuffer still, fire;

    private final FloatArrayList corners = new FloatArrayList(200_000);
    private final FloatArrayList tints = new FloatArrayList(30_000);

    SceneMesh(SceneFile scene) throws Exception {
        SceneBlocks blocks = SceneBlocks.load(scene);
        light = new CampLight((x, y, z) -> {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = blocks.getBlockState(pos);
            return state.getBlock() instanceof LeavesBlock || state.isSolidRender(blocks, pos);
        }, new Vector3f(scene.fire));
        List<String> skipped = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> entry : blocks.blocks.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            int start = corners.size(), tintStart = tints.size();
            try {
                block(blocks, pos, state);
                if (state.getLightEmission() > 0 && !near(pos, scene.fire)) {
                    light.lamp(new CampLight.Lamp(pos.getX() + 0.5f, pos.getY() + 0.3f, pos.getZ() + 0.5f, state.getLightEmission() / 30f));
                }
            } catch (RuntimeException | LinkageError e) { // one odd block mustn't cost the whole scene
                corners.size(start);
                tints.size(tintStart);
                skipped.add(ForgeRegistries.BLOCKS.getKey(state.getBlock()) + " (" + e + ")");
            }
        }
        if (!skipped.isEmpty()) LOG.warn("Menu scene: could not draw {}", skipped);
        stump(scene);
        upload();
        LOG.info("Menu scene ready: {} blocks, {} faces", blocks.blocks.size(), corners.size() / CORNER / 4);
        corners.clear();
        corners.trim();
        tints.clear();
        tints.trim();
    }

    private static boolean near(BlockPos pos, float[] fire) {
        return Math.abs(pos.getX() + 0.5f - fire[0]) < 1 && Math.abs(pos.getY() - fire[1]) < 1 && Math.abs(pos.getZ() + 0.5f - fire[2]) < 1;
    }

    private void block(SceneBlocks blocks, BlockPos pos, BlockState state) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        ModelData data = model.getModelData(blocks, pos, state, ModelData.EMPTY);
        Vec3 offset = state.getOffset(blocks, pos);
        Matrix4f at = new Matrix4f().translate((float) (pos.getX() + offset.x), (float) (pos.getY() + offset.y), (float) (pos.getZ() + offset.z));
        RandomSource random = RandomSource.create();
        long seed = state.getSeed(pos);
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (pos.getY() == 0 && side == Direction.DOWN) continue;
            // leaves hide each other: nobody sees inside the trees, and it halves the scene
            if (state.getBlock() instanceof LeavesBlock && blocks.getBlockState(next).getBlock() instanceof LeavesBlock) continue;
            if (!Block.shouldRenderFace(state, blocks, pos, side, next)) continue;
            random.setSeed(seed);
            quads(blocks, pos, state, at, model.getQuads(state, side, random, data, null));
        }
        random.setSeed(seed);
        quads(blocks, pos, state, at, model.getQuads(state, null, random, data, null));
    }

    private void quads(SceneBlocks blocks, BlockPos pos, BlockState state, Matrix4f at, List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            int tint = quad.isTinted() ? Minecraft.getInstance().getBlockColors().getColor(state, blocks, pos, quad.getTintIndex()) : -1;
            TextureAtlasSprite sprite = quad.getSprite();
            ResourceLocation name = sprite.contents().name();
            if (name.getPath().endsWith("campfire_fire")) {
                float[] flame = unpack(quad, at);
                for (int i = 0; i < 4; i++) {
                    flame[i * CORNER + 3] = (flame[i * CORNER + 3] - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
                    flame[i * CORNER + 4] = (flame[i * CORNER + 4] - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
                }
                flames.add(flame);
                flameTexture = new ResourceLocation(name.getNamespace(), "textures/" + name.getPath() + ".png");
                continue;
            }
            add(unpack(quad, at), tint);
        }
    }

    /** A short piece of log to sit on, made from the block's own model. */
    private void stump(SceneFile scene) throws CommandSyntaxException {
        BlockState state = SceneBlocks.parse(scene.stump);
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        float turn = (float) Math.toRadians(scene.facing), behind = 0.47f;
        Matrix4f at = new Matrix4f().translate(scene.camper[0] - (float) Math.sin(turn) * behind, 1, scene.camper[1] - (float) Math.cos(turn) * behind).rotateY(turn)
                .scale(scene.stumpWidth, 1, scene.stumpWidth).translate(-0.5f, scene.stumpHeight - 1, -0.5f); // the rest of the log is in the ground
        RandomSource random = RandomSource.create(1);
        for (Direction side : Direction.values()) {
            for (BakedQuad quad : model.getQuads(state, side, random, ModelData.EMPTY, null)) add(unpack(quad, at), -1);
        }
        for (BakedQuad quad : model.getQuads(state, null, random, ModelData.EMPTY, null)) add(unpack(quad, at), -1);
    }

    /** An item's model as loose faces from 0 to 1, or an empty list if it is drawn by code. */
    static List<float[]> item(ItemStack stack) {
        List<float[]> out = new ArrayList<>();
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0);
        if (model.isCustomRenderer()) return out;
        RandomSource random = RandomSource.create(1);
        Matrix4f at = new Matrix4f();
        for (Direction side : Direction.values()) {
            for (BakedQuad quad : model.getQuads(null, side, random, ModelData.EMPTY, null)) out.add(unpack(quad, at));
        }
        for (BakedQuad quad : model.getQuads(null, null, random, ModelData.EMPTY, null)) out.add(unpack(quad, at));
        return out;
    }

    private static float[] unpack(BakedQuad quad, Matrix4f at) {
        int[] raw = quad.getVertices();
        int size = raw.length / 4;
        float[] out = new float[4 * CORNER];
        Vector3f v = new Vector3f();
        for (int i = 0; i < 4; i++) {
            at.transformPosition(Float.intBitsToFloat(raw[i * size]), Float.intBitsToFloat(raw[i * size + 1]), Float.intBitsToFloat(raw[i * size + 2]), v);
            out[i * CORNER] = v.x;
            out[i * CORNER + 1] = v.y;
            out[i * CORNER + 2] = v.z;
            out[i * CORNER + 3] = Float.intBitsToFloat(raw[i * size + 4]);
            out[i * CORNER + 4] = Float.intBitsToFloat(raw[i * size + 5]);
        }
        return out;
    }

    private void add(float[] quad, int tint) {
        corners.addElements(corners.size(), quad);
        tints.add((tint >> 16 & 255) / 255f);
        tints.add((tint >> 8 & 255) / 255f);
        tints.add((tint & 255) / 255f);
    }

    static Vector3f normal(float[] q, int at, int size, Vector3f out) {
        int b = at + size, c = at + 2 * size;
        out.set(q[b] - q[at], q[b + 1] - q[at + 1], q[b + 2] - q[at + 2]).cross(q[c] - q[b], q[c + 1] - q[b + 1], q[c + 2] - q[b + 2]);
        return out.lengthSquared() < 1e-12f ? out.set(0, 1, 0) : out.normalize();
    }

    private void upload() {
        float[] q = corners.elements();
        int count = corners.size() / CORNER;
        float[] moonlit = new float[count * 3], firelit = new float[count * 3];
        Vector3f n = new Vector3f(), c = new Vector3f();
        for (int face = 0; face < count / 4; face++) {
            int first = face * 4 * CORNER, across = first + 2 * CORNER;
            normal(q, first, CORNER, n);
            float mx = (q[first] + q[across]) / 2, my = (q[first + 1] + q[across + 1]) / 2, mz = (q[first + 2] + q[across + 2]) / 2;
            for (int i = 0; i < 4; i++) {
                int at = first + i * CORNER, to = (face * 4 + i) * 3;
                // measured slightly above the face and in from its corner, or the block would shade itself
                float x = q[at] + (mx - q[at]) * 0.06f + n.x * 0.05f, y = q[at + 1] + (my - q[at + 1]) * 0.06f + n.y * 0.05f, z = q[at + 2] + (mz - q[at + 2]) * 0.06f + n.z * 0.05f;
                light.still(x, y, z, n, true, c);
                put(moonlit, to, c, face, 1);
                light.fire(x, y, z, n, true, c);
                put(firelit, to, c, face, 1 / CampLight.FIRE_RANGE);
            }
        }
        still = buffer(q, moonlit, count);
        fire = buffer(q, firelit, count);
    }

    private void put(float[] colours, int at, Vector3f c, int face, float scale) {
        colours[at] = Math.min(1, c.x * tints.getFloat(face * 3) * scale);
        colours[at + 1] = Math.min(1, c.y * tints.getFloat(face * 3 + 1) * scale);
        colours[at + 2] = Math.min(1, c.z * tints.getFloat(face * 3 + 2) * scale);
    }

    private static VertexBuffer buffer(float[] q, float[] colours, int count) {
        // the game's shared builder, as a builder of our own would never give its memory back
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        for (int i = 0; i < count; i++) {
            int at = i * CORNER;
            builder.vertex(q[at], q[at + 1], q[at + 2]).color(colours[i * 3], colours[i * 3 + 1], colours[i * 3 + 2], 1f).uv(q[at + 3], q[at + 4]).endVertex();
        }
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(builder.end());
        VertexBuffer.unbind();
        return buffer;
    }

    VertexBuffer still() {
        return still;
    }

    VertexBuffer fire() {
        return fire;
    }

    @Override
    public void close() {
        if (still != null) still.close();
        if (fire != null) fire.close();
        still = fire = null;
    }
}
