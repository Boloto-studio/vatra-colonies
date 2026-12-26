package studio.boloto.vatracolonies.menu;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModFileInfo;
import org.jetbrains.annotations.Nullable;

/** The blocks of the scene, posing as a piece of world for the block models, because there is no world on the title screen. */
final class SceneBlocks implements BlockAndTintGetter {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    final Map<BlockPos, BlockState> blocks = new HashMap<>();

    static SceneBlocks load(SceneFile scene) throws IOException, CommandSyntaxException {
        SceneBlocks out = new SceneBlocks();
        int colon = scene.structure.indexOf(':');
        IModFileInfo mod = ModList.get().getModFileById(scene.structure.substring(0, colon));
        if (mod == null) throw new IOException("the mod of " + scene.structure + " is missing");
        Path file = mod.getFile().findResource(scene.structure.substring(colon + 1).split("/"));
        CompoundTag tag;
        try (InputStream in = Files.newInputStream(file)) {
            tag = NbtIo.readCompressed(in);
        }
        Map<BlockPos, BlockState> plan = tag.contains("size_x") ? blueprint(tag) : structure(tag);

        int middleX = 0, middleZ = 0;
        for (BlockPos pos : plan.keySet()) {
            middleX = Math.max(middleX, pos.getX());
            middleZ = Math.max(middleZ, pos.getZ());
        }
        middleX /= 2;
        middleZ /= 2;
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int x = -scene.ground; x <= scene.ground; x++) {
            for (int z = -scene.ground; z <= scene.ground; z++) {
                if (x * x + z * z <= scene.ground * scene.ground) out.blocks.put(new BlockPos(middleX + x, 0, middleZ + z), grass);
            }
        }
        out.blocks.putAll(plan);
        for (int[] at : scene.remove) out.blocks.remove(new BlockPos(at[0], at[1], at[2]));
        for (SceneFile.Placed add : scene.add) {
            out.blocks.put(new BlockPos(add.at[0], add.at[1], add.at[2]), parse(add.block));
        }
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState(), leaves = Blocks.SPRUCE_LEAVES.defaultBlockState();
        Grove.plant(scene.trees, scene.treesFrom[0], scene.treesFrom[1], middleX, middleZ, scene.eye, scene.look, scene.seed, (x, y, z, trunk) -> {
            BlockPos pos = new BlockPos(x, y, z);
            if (trunk) out.blocks.put(pos, log);
            else out.blocks.putIfAbsent(pos, leaves);
        });
        return out;
    }

    static BlockState parse(String block) throws CommandSyntaxException {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), block, false).blockState();
    }

    /** A vanilla structure file. */
    private static Map<BlockPos, BlockState> structure(CompoundTag tag) {
        ListTag palette = tag.contains("palettes") ? tag.getList("palettes", Tag.TAG_LIST).getList(0) : tag.getList("palette", Tag.TAG_COMPOUND);
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (Tag t : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag block = (CompoundTag) t;
            ListTag at = block.getList("pos", Tag.TAG_INT);
            BlockPos pos = new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2));
            put(out, pos, palette.getCompound(block.getInt("state")));
        }
        return out;
    }

    /** A Structurize building plan: two block numbers in every int, x first, then z, then y. */
    private static Map<BlockPos, BlockState> blueprint(CompoundTag tag) {
        int sx = tag.getShort("size_x"), sy = tag.getShort("size_y"), sz = tag.getShort("size_z");
        ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
        int[] packed = tag.getIntArray("blocks");
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (int i = 0; i < sx * sy * sz; i++) {
            int id = (i & 1) == 0 ? packed[i / 2] >>> 16 : packed[i / 2] & 0xFFFF;
            put(out, new BlockPos(i % sx, i / (sx * sz), i / sx % sz), palette.getCompound(id));
        }
        return out;
    }

    private static void put(Map<BlockPos, BlockState> out, BlockPos pos, CompoundTag tag) {
        String name = tag.getString("Name");
        // Structurize's placeholders: "solid" is whatever ground was there, the others mean nothing here
        if (name.startsWith("structurize:")) {
            if (pos.getY() == 0) out.put(pos, Blocks.GRASS_BLOCK.defaultBlockState());
            return;
        }
        BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag);
        if (!state.isAir()) out.put(pos, state);
        else if (pos.getY() == 0) out.put(pos, AIR); // a hole in the ground stays one
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return blocks.getOrDefault(pos, AIR);
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return Fluids.EMPTY.defaultFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        if (resolver == BiomeColors.WATER_COLOR_RESOLVER) return 0x3F76E4;
        return resolver == BiomeColors.GRASS_COLOR_RESOLVER ? 0x6B8C52 : 0x5C8A45;
    }

    // light is worked out by CampLight; these only satisfy models that ask
    @Override
    public float getShade(Direction side, boolean shade) {
        return 1;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        throw new UnsupportedOperationException("the menu has no world light"); // a block that asks for it is left out
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        return 15;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int darken) {
        return 15;
    }

    @Override
    public int getHeight() {
        return 64;
    }

    @Override
    public int getMinBuildHeight() {
        return 0;
    }
}
