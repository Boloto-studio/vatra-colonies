package studio.boloto.vatracolonies.world;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * The architect's cutter (Domum Ornamentum) can cut slabs, stairs, walls and fences from any block, also where the game already has
 * exactly that block: "Oak Planks Slab" next to "Oak Slab". Where an ordinary one exists, it is used instead.
 * Doors and trapdoors stay, because the cutter's look different.
 */
public final class PlainShapes {
    private record Shape(String ending, Class<? extends Block> type) {}

    private static final Map<String, Shape> SHAPES = Map.of(
            "domum_ornamentum:vanilla_slab_compat", new Shape("slab", SlabBlock.class),
            "domum_ornamentum:vanilla_stairs_compat", new Shape("stairs", StairBlock.class),
            "domum_ornamentum:vanilla_wall_compat", new Shape("wall", WallBlock.class),
            "domum_ornamentum:vanilla_fence_compat", new Shape("fence", FenceBlock.class),
            "domum_ornamentum:vanilla_fence_gate_compat", new Shape("fence_gate", FenceGateBlock.class));
    private static final Map<String, Optional<Block>> KNOWN = new ConcurrentHashMap<>();

    private PlainShapes() {}

    /** The ordinary block for a cutter block with this texture data, or null if there is none. */
    public static Block find(Block cut, CompoundTag textures) {
        String id = BuiltInRegistries.BLOCK.getKey(cut).toString();
        if (textures == null || textures.size() != 1 || !SHAPES.containsKey(id)) return null;
        String material = textures.getString(textures.getAllKeys().iterator().next());
        return KNOWN.computeIfAbsent(id + "|" + material, key -> look(SHAPES.get(id), ResourceLocation.tryParse(material))).orElse(null);
    }

    private static Optional<Block> look(Shape shape, ResourceLocation material) {
        if (material == null) return Optional.empty();
        String name = material.getPath();
        List<String> names = name.endsWith("_planks") ? List.of(name.substring(0, name.length() - 7))
                : name.endsWith("_block") ? List.of(name, name.substring(0, name.length() - 6))
                : name.endsWith("s") ? List.of(name, name.substring(0, name.length() - 1)) : List.of(name);
        for (String base : names) {
            Block block = BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(material.getNamespace(), base + "_" + shape.ending)).orElse(null);
            if (shape.type.isInstance(block) && block.asItem() instanceof BlockItem && block.asItem() != Items.AIR) return Optional.of(block);
        }
        return Optional.empty();
    }

    /** What the cutter should hand out instead, or null to leave it. */
    public static ItemStack item(ItemStack cut) {
        if (!(cut.getItem() instanceof BlockItem item) || cut.getTag() == null) return null;
        Block plain = find(item.getBlock(), cut.getTag().getCompound("textureData"));
        return plain == null ? null : new ItemStack(plain, cut.getCount());
    }

    /** The ordinary block turned the same way as the cutter's, or null to leave it. */
    public static BlockState state(BlockState cut, CompoundTag blockEntity) {
        Block plain = blockEntity == null ? null : find(cut.getBlock(), blockEntity.getCompound("textureData"));
        if (plain == null) return null;
        BlockState result = plain.defaultBlockState();
        for (Property<?> from : cut.getProperties()) {
            Property<?> to = plain.getStateDefinition().getProperty(from.getName());
            if (to != null) result = copy(cut, from, result, to);
        }
        return result;
    }

    private static <A extends Comparable<A>, B extends Comparable<B>> BlockState copy(BlockState cut, Property<A> from, BlockState result, Property<B> to) {
        return to.getValue(from.getName(cut.getValue(from))).map(value -> result.setValue(to, value)).orElse(result);
    }
}
