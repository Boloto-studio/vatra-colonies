package studio.boloto.vatracolonies.music;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsClaim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.world.WorldConfig;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Decides once a second for every player whether they are in a battle, and tells their game, which plays the music (BattleMusic).
 * Only the server knows whom a creature is after, so a zombie behind a cave wall doesn't count.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class BattleWatch {
    /** From the most to the least important. */
    public enum Kind { BOSS, SIEGE, DUEL, SEA, BATTLE, NONE }

    /** To the client: the battle going on, and which boss it is ("" if none). */
    public record News(Kind kind, String boss) {
        static final News PEACE = new News(Kind.NONE, "");
    }

    private static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("forge", "bosses"));
    /** A fight breaks off after this many ticks without a blow. */
    private static final int BLOWS_APART = 120, DUEL = 300, CITY = 300, SEA = 400;
    private static final double BOSS_RANGE = 48, SEA_RANGE = 96, SIEGE_CHUNKS = 4;

    private static final class Fighter {
        News told = News.PEACE, seen = News.PEACE;
        long lastSeen, duelUntil, fightFrom, lastBlow = Long.MIN_VALUE / 2, seaUntil, shotsFrom;
        int shots;
    }

    private static final Map<UUID, Fighter> FIGHTERS = new HashMap<>();
    /** Cities whose people were hurt, and until when that counts. */
    private static final Map<Integer, Long> CITIES = new HashMap<>();

    private BattleWatch() {}

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || (player.tickCount + player.getId()) % 20 != 0) return;
        Fighter fighter = FIGHTERS.computeIfAbsent(player.getUUID(), id -> new Fighter());
        long now = player.server.getTickCount();
        News news = WorldConfig.BATTLE_MUSIC.get() && player.isAlive() && !player.isSpectator() ? look(player, fighter, now) : News.PEACE;
        if (news.kind() != Kind.NONE) {
            // while something bigger was seen a moment ago, keep its song
            if (news.kind().compareTo(fighter.seen.kind()) <= 0 || now - fighter.lastSeen > hold()) {
                fighter.seen = news;
                fighter.lastSeen = now;
            } else news = fighter.seen;
        } else if (player.isAlive() && now - fighter.lastSeen <= hold()) news = fighter.seen;
        else fighter.seen = News.PEACE;
        if (news.equals(fighter.told)) return;
        fighter.told = news;
        Network.sendTo(player, news);
    }

    private static int hold() {
        return WorldConfig.BATTLE_CALM_SECONDS.get() * 20;
    }

    private static News look(ServerPlayer player, Fighter fighter, long now) {
        ServerLevel level = player.serverLevel();
        int near = WorldConfig.BATTLE_RANGE.get(), after = 0, soldiers = 0;
        boolean strong = false, recruits = ModList.get().isLoaded("recruits");
        String boss = null;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(Math.max(near, BOSS_RANGE)), Mob::isAlive)) {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive()) continue;
            boolean close = mob.distanceToSqr(player) <= near * near;
            if (recruits && Soldiers.of(mob, player)) {
                if (close) soldiers++;
                continue;
            }
            if (!onOurSide(target, player)) continue;
            if (target instanceof Player && (mob.getType().is(BOSSES) || mob instanceof Enemy && mob.getMaxHealth() >= WorldConfig.BATTLE_BOSS_HEALTH.get()))
                boss = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()));
            if (!close) continue;
            after++;
            strong |= mob.getMaxHealth() >= WorldConfig.BATTLE_STRONG_HEALTH.get();
        }
        if (boss != null) return new News(Kind.BOSS, boss);
        if (siege(player, level, now, recruits)) return new News(Kind.SIEGE, "");
        if (now < fighter.duelUntil) return new News(Kind.DUEL, "");
        if (now < fighter.seaUntil) return new News(Kind.SEA, "");
        boolean longFight = now - fighter.lastBlow <= BLOWS_APART && fighter.lastBlow - fighter.fightFrom >= WorldConfig.BATTLE_LONG_SECONDS.get() * 20L;
        if (strong || longFight || after >= WorldConfig.BATTLE_ENEMIES.get() || soldiers >= WorldConfig.BATTLE_SOLDIERS.get()) return new News(Kind.BATTLE, "");
        return News.PEACE;
    }

    /** Players, citizens, and the player's own animals and soldiers. */
    private static boolean onOurSide(LivingEntity target, ServerPlayer player) {
        return target instanceof Player || target instanceof AbstractEntityCitizen
                || target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())
                || ModList.get().isLoaded("recruits") && Soldiers.of(target, player);
    }

    private static boolean siege(ServerPlayer player, ServerLevel level, long now, boolean recruits) {
        BlockPos here = player.blockPosition();
        Raid raid = level.getRaidAt(here);
        if (raid != null && raid.isActive() && !raid.isOver()) return true;
        if (recruits && Soldiers.siegeNear(level, new ChunkPos(here))) return true;
        IColony city = IColonyManager.getInstance().getColonyByPosFromWorld(level, here);
        return city != null && (city.getRaiderManager().isRaided() || now < CITIES.getOrDefault(city.getID(), 0L));
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent event) {
        if (event.getAmount() <= 0 || event.getEntity().level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        LivingEntity hurt = event.getEntity();
        if (attacker == hurt || hurt.getServer() == null) return;
        long now = hurt.getServer().getTickCount();
        if (hurt instanceof ServerPlayer one && attacker instanceof ServerPlayer other) {
            fighter(one).duelUntil = now + DUEL;
            fighter(other).duelUntil = now + DUEL;
        } else if (hurt instanceof ServerPlayer player) blow(player, now);
        else if (attacker instanceof ServerPlayer player && (hurt instanceof Enemy || hurt instanceof Mob mob && mob.getTarget() == player)) blow(player, now);
        else if (hurt instanceof AbstractEntityCitizen citizen && !(attacker instanceof AbstractEntityCitizen) && citizen.getCitizenColonyHandler().getColonyOrRegister() != null)
            CITIES.put(citizen.getCitizenColonyHandler().getColonyOrRegister().getID(), now + CITY);
    }

    private static void blow(ServerPlayer player, long now) {
        Fighter fighter = fighter(player);
        if (now - fighter.lastBlow > BLOWS_APART) fighter.fightFrom = now;
        fighter.lastBlow = now;
    }

    private static Fighter fighter(ServerPlayer player) {
        return FIGHTERS.computeIfAbsent(player.getUUID(), id -> new Fighter());
    }

    /** Ship cannons: a sea battle from the third shot within 20 seconds. */
    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.loadedFromDisk()) return;
        Entity ball = event.getEntity();
        ResourceLocation type = ForgeRegistries.ENTITY_TYPES.getKey(ball.getType());
        if (type == null || !type.getNamespace().equals("smallships") || !type.getPath().contains("cannon")) return;
        long now = level.getServer().getTickCount();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(ball) > SEA_RANGE * SEA_RANGE) continue;
            Fighter fighter = fighter(player);
            if (now - fighter.shotsFrom > SEA) {
                fighter.shotsFrom = now;
                fighter.shots = 0;
            }
            if (++fighter.shots >= 3) fighter.seaUntil = now + SEA;
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        FIGHTERS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        FIGHTERS.clear();
        CITIES.clear();
    }

    /** Only touched when Villager Recruits is there. */
    private static final class Soldiers {
        static boolean of(Entity entity, ServerPlayer player) {
            return entity instanceof AbstractRecruitEntity soldier && player.getUUID().equals(soldier.getOwnerUUID());
        }

        static boolean siegeNear(ServerLevel level, ChunkPos here) {
            if (ClaimEvents.recruitsClaimManager == null || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return false;
            for (RecruitsClaim claim : ClaimEvents.recruitsClaimManager.getActiveSieges())
                for (ChunkPos chunk : claim.getClaimedChunks()) if (chunk.getChessboardDistance(here) <= SIEGE_CHUNKS) return true;
            return false;
        }
    }
}
