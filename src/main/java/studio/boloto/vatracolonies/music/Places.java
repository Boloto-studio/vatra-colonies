package studio.boloto.vatracolonies.music;

import circuitlord.reactivemusic.SongpackEventType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;

/** Places Reactive Music has names for but never notices: snow on the ground, deserts and rivers. Rivers count as BOAT, like sailing does. */
public final class Places {
    private static final TagKey<Biome> DESERT = TagKey.create(Registries.BIOME, new ResourceLocation("forge", "is_desert"));

    private Places() {}

    public static void add(Map<SongpackEventType, Boolean> places) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || game.level == null) return;
        Level level = game.level;
        BlockPos at = game.player.blockPosition();
        var biome = level.getBiome(at);
        boolean overworld = level.dimension() == Level.OVERWORLD;
        places.put(SongpackEventType.SNOW, overworld && snowy(level, at));
        places.put(SongpackEventType.DESERT, overworld && (biome.is(DESERT) || biome.is(BiomeTags.IS_BADLANDS)));
        if (overworld && biome.is(BiomeTags.IS_RIVER)) places.put(SongpackEventType.BOAT, true);
    }

    /** Snow or ice lies on most of nine spots around the player, so winter counts too. */
    private static boolean snowy(Level level, BlockPos at) {
        int snow = 0;
        for (int x = -8; x <= 8; x += 8) for (int z = -8; z <= 8; z += 8) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, at.offset(x, 0, z)).below();
            var ground = level.getBlockState(top);
            if (ground.is(BlockTags.SNOW) || ground.is(BlockTags.ICE)) snow++;
        }
        return snow >= 5;
    }
}
