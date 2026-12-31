package studio.boloto.vatracolonies.music;

import circuitlord.reactivemusic.SongpackEventType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;

/** Places Reactive Music doesn't notice by itself. SNOW is only falling snow there; here lying snow counts too. Its BIOMETAG only looks at Forge's
 *  groups of biomes, but forests, beaches, rivers and badlands are Minecraft's own groups. */
public final class Places {
    /** Low health counts for this long after the last moment of it, so the music doesn't jump back and forth while a player heals and gets hurt. */
    private static final int LOW_HEALTH = 1200;
    private static long lowUntil;

    private Places() {}

    public static void add(Map<SongpackEventType, Boolean> places, Map<TagKey<Biome>, Boolean> groups) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || game.level == null) return;
        Level level = game.level;
        BlockPos at = game.player.blockPosition();
        long now = net.minecraft.Util.getMillis() / 50;
        if (!game.player.isAlive()) lowUntil = 0;
        else if (places.getOrDefault(SongpackEventType.DYING, false)) lowUntil = now + LOW_HEALTH;
        places.put(SongpackEventType.DYING, now < lowUntil);
        if (level.dimension() == Level.OVERWORLD && snowy(level, at)) places.put(SongpackEventType.SNOW, true);
        var biome = level.getBiome(at);
        String city = city(level, at);
        groups.replaceAll((group, inside) -> inside || group.location().getPath().equals(city) || biome.is(TagKey.create(Registries.BIOME, new ResourceLocation("minecraft", group.location().getPath()))));
    }

    /** BIOMETAG=IS_CITY_MEDIEVAL_OAK is a city whose main building style is Medieval Oak. */
    private static String city(Level level, BlockPos at) {
        var city = com.minecolonies.api.colony.IColonyManager.getInstance().getClosestColonyView(level, at);
        if (city == null || !city.isCoordInColony(level, at) || city.getStructurePack() == null) return "";
        return "is_city_" + city.getStructurePack().toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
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
