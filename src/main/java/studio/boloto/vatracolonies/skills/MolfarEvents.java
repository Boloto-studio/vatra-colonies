package studio.boloto.vatracolonies.skills;

import io.redspace.ironsspellbooks.api.events.*;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.MagicHelper;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.effect.SummonTimer;
import io.redspace.ironsspellbooks.entity.mobs.MagicSummon;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.*;

import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;
import static studio.boloto.vatracolonies.skills.Skills.molfar;

/** The Molfar skills that need code. The numbers are the ones on the approved tree (drafts/skill-trees/molfar.py). */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class MolfarEvents {
    private static final int MINUTE = 1200, NEVER = -10000;
    private static final float HEALTH_PER_MANA = .1f; // Blood Price: 10 missing mana cost half a heart
    private static final Set<String> TELEPORTS = Set.of("teleport", "blood_step", "frost_step", "thunder_step", "recall", "portal");

    private static final Map<Player, Caster> CASTERS = new WeakHashMap<>();
    private static final Map<LivingEntity, Marked> MARKED = new WeakHashMap<>(); // Evocation: summoned creatures hit harder
    private static final Map<LivingEntity, Long> DREAD = new WeakHashMap<>();
    private static final Map<LivingEntity, Chill> CHILL = new WeakHashMap<>();
    private static final Set<LivingEntity> ROOTED = new HashSet<>(); // poisoned and slowed by Deep Roots
    private static ServerPlayer casting, hitting;
    private static boolean forking;
    private static LivingEntity healed; // the next healing on this one comes from healer's spell
    private static ServerPlayer healer;

    /** One player's magic in the last few seconds. */
    private static final class Caster {
        int casts, castTick = NEVER, teleportTick = NEVER, missTick = NEVER, landTick = NEVER, forkTick = NEVER, tailwind = NEVER;
        boolean fresh, free;
        double boost = 1;
    }

    private record Marked(ServerPlayer by, long until) {}

    private static final class Chill {
        int hits;
        long last, again;
        UUID by;
    }

    private MolfarEvents() {}

    private static Caster of(Player player) {
        return CASTERS.computeIfAbsent(player, p -> new Caster());
    }

    private static boolean has(Entity entity, String skill) {
        return Skills.has(entity, molfar(skill));
    }

    private static String school(AbstractSpell spell) {
        return spell.getSchoolType().getId().getPath();
    }

    /** The school of a spell's damage, or null. Fire on the ground and poison clouds aren't "spell damage" to the spell mod. */
    private static String school(DamageSource source) {
        if (source instanceof SpellDamageSource spell && spell.spell() != null) return school(spell.spell());
        ResourceLocation type = source.typeHolder().unwrapKey().map(k -> k.location()).orElse(null);
        if (type == null || !type.getNamespace().equals("irons_spellbooks")) return null;
        return switch (type.getPath()) {
            case "fire_field" -> "fire";
            case "poison_cloud" -> "nature";
            case "dragon_breath_pool" -> "ender";
            case "heartstop" -> "blood";
            default -> type.getPath().endsWith("_magic") ? type.getPath().replace("_magic", "") : null;
        };
    }

    /** Who summoned the creature that did this, or null. The spell mod names the summoner as the attacker. */
    private static ServerPlayer summoner(DamageSource source) {
        Entity creature = source.getDirectEntity() instanceof MagicSummon ? source.getDirectEntity() : source.getEntity();
        return creature instanceof MagicSummon summon && summon.getSummoner() instanceof ServerPlayer owner ? owner : null;
    }

    /** The player whose own spell did this. */
    private static ServerPlayer caster(DamageSource source) {
        return summoner(source) == null && source.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer) && school(source) != null ? player : null;
    }

    // ---- mana, called from the mixins ----------------------------------------------------------------------------

    /** What a spell costs this player. Works on the client too, because the discounts are attributes. */
    public static float cost(Player player, AbstractSpell spell, int cost) {
        float part = SkillAttributes.value(player, SkillAttributes.SPELL_COST.get(school(spell)));
        if (TELEPORTS.contains(spell.getSpellResource().getPath())) part *= SkillAttributes.value(player, SkillAttributes.TELEPORT_COST);
        return cost * part;
    }

    /** The mana a player must have to start a spell. */
    public static int needed(Player player, AbstractSpell spell, int cost) {
        if (!(player instanceof ServerPlayer caster)) return cost;
        float real = cost(player, spell, cost);
        return stormReady(caster) || canPayInBlood(caster, real) ? 0 : (int) real;
    }

    /** Lets a long spell go on without mana when it's free or paid with health. */
    public static float manaToGoOn(Player player, float mana, int cost) {
        return of(player).free || player instanceof ServerPlayer caster && mana < cost * 2 && canPayInBlood(caster, cost) ? Float.MAX_VALUE : mana;
    }

    private static boolean canPayInBlood(ServerPlayer player, float cost) {
        float missing = cost - MagicData.getPlayerMagicData(player).getMana();
        return missing > 0 && has(player, "blood_price") && player.getHealth() - missing * HEALTH_PER_MANA >= 1;
    }

    private static boolean stormReady(ServerPlayer player) {
        Caster caster = of(player);
        return has(player, "storm_caller") && caster.casts >= 5 && Fighter.within(player, caster.castTick, 200);
    }

    // ---- casting -------------------------------------------------------------------------------------------------

    public static void castStarts(ServerPlayer player) {
        casting = player;
    }

    public static void castEnds(ServerPlayer player, AbstractSpell spell) {
        casting = null;
        boost(player, 1);
        if (TELEPORTS.contains(spell.getSpellResource().getPath())) teleported(player);
    }

    private static void boost(ServerPlayer player, double boost) {
        Fighter.bonus(player, "irons_spellbooks:spell_power", "vatra.skill.molfar.boost", boost - 1, MULTIPLY_TOTAL, boost != 1);
    }

    private static void teleported(ServerPlayer player) {
        Caster caster = of(player);
        caster.teleportTick = caster.missTick = caster.landTick = player.tickCount;
    }

    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && (event instanceof EntityTeleportEvent.EnderPearl || event instanceof EntityTeleportEvent.ChorusFruit)) teleported(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStart(SpellPreCastEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) of(player).fresh = true;
    }

    /** Once for a normal spell, and twice a second while a long one is held. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCast(SpellOnCastEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Caster caster = of(player);
        AbstractSpell spell = io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(event.getSpellId());
        MagicData magic = MagicData.getPlayerMagicData(player);
        boolean again = magic.getPlayerRecasts().hasRecastForSpell(event.getSpellId()); // the next shot of a spell that's already paid for
        if (caster.fresh && !again) {
            caster.boost = 1;
            boolean storm = stormReady(player);
            caster.casts = storm ? 0 : Fighter.within(player, caster.castTick, 200) ? caster.casts + 1 : 1;
            caster.castTick = player.tickCount;
            caster.free = storm || has(player, "echo") && player.getRandom().nextInt(10) == 0;
            if (storm) caster.boost *= 1.25;
            if (has(player, "out_of_nowhere") && Fighter.within(player, caster.teleportTick, 60)) {
                caster.boost *= 1.4;
                caster.teleportTick = NEVER;
            }
            if (caster.free) player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.4f);
            KozakEvents.experience(player, Skills.MOLFAR, Math.min(60, event.getOriginalManaCost() * .4)); // casting at nothing gives very little
        }
        caster.fresh = false;
        boost(player, caster.boost);
        if (event.getSchoolType().getId().getPath().equals("lightning") && has(player, "tailwind")) caster.tailwind = player.tickCount;

        float cost = caster.free ? 0 : cost(player, spell, event.getManaCost());
        if (event.getCastSource().consumesMana() && !again && canPayInBlood(player, cost)) {
            player.setHealth(player.getHealth() - (cost - magic.getMana()) * HEALTH_PER_MANA);
            player.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY(.6), player.getZ(), 4, .3, .3, .3, .05);
        }
        int whole = (int) cost; // 4.5 mana is sometimes 4 and sometimes 5
        event.setManaCost(whole + (player.getRandom().nextFloat() < cost - whole ? 1 : 0));
    }

    @SubscribeEvent
    public static void onLevel(ModifySpellLevelEvent event) {
        if (event.getEntity() instanceof Player player && event.getSpell() != null) {
            event.addLevels(Math.round(SkillAttributes.value(player, SkillAttributes.SPELL_LEVEL.get(school(event.getSpell())))) - 1);
        }
    }

    /** Quick Spark. Held spells last longer instead, like the spell mod's own casting speed. */
    public static int castTime(LivingEntity entity, AbstractSpell spell, int time) {
        if (!(entity instanceof Player player) || !school(spell).equals("lightning")) return time;
        double faster = SkillAttributes.extra(player, SkillAttributes.QUICK_SPARK);
        return (int) Math.round(time * (spell.getCastType() == CastType.CONTINUOUS ? 1 + faster : 1 - faster));
    }

    // ---- spells hitting ------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (target.level().isClientSide) return;
        long now = target.level().getGameTime();
        if (source.getEntity() instanceof LivingEntity attacker && DREAD.getOrDefault(attacker, 0L) > now) event.setAmount(event.getAmount() * .8f);
        ServerPlayer owner = summoner(source);
        if (owner != null) {
            Marked marked = MARKED.get(target);
            if (marked != null && marked.by == owner && marked.until > now) event.setAmount(event.getAmount() * 1.25f);
        }
        ServerPlayer player = caster(source);
        if (player != null && player != target && !forking) event.setAmount(event.getAmount() * strike(player, target, school(source), now));

        if (target instanceof ServerPlayer victim && has(victim, "guardian_spirit") && source.getEntity() != null && event.getAmount() > 0) {
            MagicData magic = MagicData.getPlayerMagicData(victim);
            int full = (int) victim.getAttributeValue(AttributeRegistry.MAX_MANA.get());
            if (full > 0 && magic.getMana() >= full) {
                magic.setMana(full / 2f);
                event.setCanceled(true);
                victim.level().playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1, .8f);
                victim.serverLevel().sendParticles(ParticleTypes.END_ROD, victim.getX(), victim.getY(.6), victim.getZ(), 15, .4, .6, .4, .05);
            }
        }
    }

    private static float strike(ServerPlayer player, LivingEntity target, String school, long now) {
        float special = 1;
        if (target.isOnFire() && has(player, "heart_of_the_fire")) special *= 1.2f;
        if (slowed(target) && has(player, "brittle")) special *= 1.2f;
        switch (school) {
            case "holy" -> { if (target.getMobType() == MobType.UNDEAD && has(player, "no_rest_for_the_dead")) special *= 1.15f; }
            case "blood" -> { if (player.getHealth() < player.getMaxHealth() / 2 && has(player, "cornered")) special *= 1.2f; }
            case "evocation" -> { if (has(player, "marked")) MARKED.put(target, new Marked(player, now + 100)); }
            case "eldritch" -> { if (has(player, "dread")) DREAD.put(target, now + 100); }
            case "ice" -> {
                if (has(player, "cold_grip")) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), player);
                if (has(player, "frozen_solid")) freeze(player, target, now);
            }
            default -> {}
        }
        return special;
    }

    private static boolean slowed(LivingEntity target) {
        return target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || target.getTicksFrozen() > 0 || ROOTED.contains(target)
                || target.getActiveEffects().stream().anyMatch(e -> "chilled".equals(BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect()).getPath()));
    }

    /** Three Ice hits within three seconds of each other. The same enemy can't be frozen again for six seconds, or a held spell would never let it go. */
    private static void freeze(ServerPlayer player, LivingEntity target, long now) {
        Chill chill = CHILL.computeIfAbsent(target, t -> new Chill());
        if (now < chill.again || !target.canChangeDimensions()) return; // not bosses
        boolean inARow = player.getUUID().equals(chill.by) && now - chill.last <= 60;
        if (inARow && now == chill.last) return;
        chill.hits = inARow ? chill.hits + 1 : 1;
        chill.last = now;
        chill.by = player.getUUID();
        if (chill.hits < 3) return;
        chill.hits = 0;
        chill.again = now + 120;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9, false, false), player);
        ((ServerLevel) target.level()).sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(.5), target.getZ(), 30, .4, .7, .4, .02);
        target.level().playSound(null, target.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .7f, 1.5f);
    }

    /** Forked Bolt. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        ServerPlayer player = target.level().isClientSide || forking ? null : caster(event.getSource());
        if (player == null || player == target || !"lightning".equals(school(event.getSource())) || !has(player, "forked_bolt") || of(player).forkTick == player.tickCount) return;
        of(player).forkTick = player.tickCount;
        float amount = event.getAmount() * .4f;
        DamageSource source = event.getSource();
        KozakEvents.later(player, () -> target.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(6),
                        e -> e != target && e.isAlive() && KozakEvents.isEnemy(e, player)).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(target))).ifPresent(other -> {
                    Vec3 from = target.getBoundingBox().getCenter(), way = other.getBoundingBox().getCenter().subtract(from);
                    for (int i = 0; i <= 12; i++) {
                        Vec3 at = from.add(way.scale(i / 12.0));
                        player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, .05, .05, .05, 0);
                    }
                    int invulnerable = other.invulnerableTime;
                    forking = true;
                    try {
                        other.invulnerableTime = 0;
                        other.hurt(source, amount);
                    } finally {
                        forking = false;
                        other.invulnerableTime = invulnerable;
                    }
                }));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeDamage(LivingDamageEvent event) {
        hitting = event.getSource().getEntity() instanceof ServerPlayer player ? player : null; // the spell mod sets things on fire in this event
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        hitting = null;
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || event.getAmount() <= 0) return;
        double worth = KozakEvents.worth(target, Math.min(event.getAmount(), target.getHealth()));
        ServerPlayer player = caster(event.getSource());
        if (player != null && player != target && KozakEvents.isEnemy(target, player)) KozakEvents.experience(player, Skills.MOLFAR, worth);
        // creatures fight on their own, so they earn their summoner a bit less
        ServerPlayer owner = summoner(event.getSource());
        if (owner != null && KozakEvents.isEnemy(target, owner)) {
            KozakEvents.experience(owner, Skills.MOLFAR, worth * .75);
        }
    }

    /** Long Burn: called when anything is set on fire. */
    public static int burn(Entity target, int ticks) {
        if (!(target instanceof LivingEntity living) || target.level().isClientSide) return ticks;
        ServerPlayer by = hitting != null ? hitting : casting;
        if (by == null && living.getLastHurtByMob() instanceof ServerPlayer player && living.tickCount - living.getLastHurtByMobTimestamp() <= 1) by = player;
        return by != null && by != target && has(by, "long_burn") ? ticks * 3 / 2 : ticks;
    }

    // ---- kills ---------------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        ServerPlayer player = caster(event.getSource());
        if (player != null && player != dead) {
            String school = school(event.getSource());
            if (school.equals("blood") && has(player, "leech")) player.heal(2);
            if (school.equals("eldritch") && has(player, "nameless") && Fighter.ready(player, molfar("nameless"), MINUTE)) {
                KozakEvents.later(player, () -> { // after the killing spell got its own waiting time
                    ((MagicManager) MagicHelper.MAGIC_MANAGER).clearCooldowns(player);
                    player.level().playSound(null, player.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1.5f, .7f);
                });
            }
        }
        ServerPlayer owner = summoner(event.getSource());
        if (owner != null && event.getSource().getEntity() != owner && KozakEvents.isEnemy(dead, owner)) KozakEvents.countKill(owner);
        if (dead.isOnFire() && dead.getKillCredit() instanceof ServerPlayer killer && has(killer, "wildfire")) {
            for (LivingEntity other : dead.level().getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(4), e -> e != dead && e.isAlive() && KozakEvents.isEnemy(e, killer))) {
                if (other.fireImmune()) continue;
                other.setLastHurtByPlayer(killer);
                hitting = killer; // so Long Burn counts here too
                other.setSecondsOnFire(5);
                hitting = null;
                ((ServerLevel) dead.level()).sendParticles(ParticleTypes.FLAME, other.getX(), other.getY(.5), other.getZ(), 12, .3, .5, .3, .03);
            }
        }
        if (dead.hasEffect(MobEffects.POISON)) {
            for (Player near : dead.level().players()) {
                if (near != dead && near.distanceToSqr(dead) <= 64 && has(near, "gift_of_the_forest") && KozakEvents.isEnemy(dead, (ServerPlayer) near)) near.heal(4);
            }
        }
    }

    // ---- healing -------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onSpellHeal(SpellHealEvent event) {
        healed = event.getEntity() instanceof ServerPlayer ? event.getTargetEntity() : null;
        healer = event.getEntity() instanceof ServerPlayer player ? player : null;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHeal(LivingHealEvent event) {
        if (healed == null || event.getEntity() != healed) return;
        ServerPlayer player = healer;
        healed = null;
        healer = null;
        boolean self = event.getEntity() == player;
        if (!self && has(player, "healer")) event.setAmount(event.getAmount() * 1.2f);
        float real = Math.min(event.getAmount(), event.getEntity().getMaxHealth() - event.getEntity().getHealth());
        if (real <= 0) return;
        KozakEvents.experience(player, Skills.MOLFAR, real * 25);
        if (!self && has(player, "shared_blessing")) player.heal(real / 2);
    }

    // ---- summoned creatures --------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onSummon(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || event.getLevel().isClientSide || !(event.getEntity() instanceof MagicSummon summon) || !(event.getEntity() instanceof LivingEntity creature)
                || !(summon.getSummoner() instanceof ServerPlayer owner)) return;
        if (has(owner, "many_voices")) {
            for (MobEffectInstance effect : creature.getActiveEffects()) if (effect.getEffect() instanceof SummonTimer) Fighter.setDuration(effect, 2);
        }
        if (has(owner, "tough_spirits")) {
            Fighter.bonus(creature, "minecraft:generic.max_health", molfar("tough_spirits"), .25, MULTIPLY_BASE, true, true);
            creature.setHealth(creature.getMaxHealth());
        }
    }

    // ---- effects, moving, hiding ---------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Added event) {
        MobEffectInstance effect = event.getEffectInstance();
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        if (effect.getEffect() instanceof SummonTimer && has(entity, "many_voices")) Fighter.setDuration(effect, 2); // the timer the player sees
        if (effect.getEffect() != MobEffects.POISON) return;
        if (has(entity, "antidote")) Fighter.setDuration(effect, .5);
        // poison clouds don't say whose they are, but they hurt first
        Entity by = event.getEffectSource() != null ? event.getEffectSource() : entity.getLastHurtByMob();
        if (by != entity && has(by, "deep_roots")) {
            ROOTED.add(entity);
            roots(entity, true);
        }
    }

    private static void roots(LivingEntity target, boolean on) {
        Fighter.bonus(target, "minecraft:generic.movement_speed", molfar("deep_roots"), -.2, MULTIPLY_TOTAL, on);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ROOTED.isEmpty()) return;
        ROOTED.removeIf(target -> {
            if (target.isAlive() && !target.isRemoved() && target.hasEffect(MobEffects.POISON)) return false;
            roots(target, false);
            return true;
        });
    }

    /** Afterimage and Barefoot. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSource().is(DamageTypes.SWEET_BERRY_BUSH) && has(player, "barefoot")) event.setCanceled(true);
        Caster caster = of(player);
        if (event.getSource().getEntity() != null && event.getSource().getEntity() != player && Fighter.within(player, caster.missTick, 40) && has(player, "afterimage")) {
            caster.missTick = NEVER;
            event.setCanceled(true);
            player.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY(.5), player.getZ(), 25, .3, .6, .3, .05);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && has(player, "cats_landing") && Fighter.within(player, of(player).landTick, 60)) event.setCanceled(true);
    }

    /** Silent Step: only things that listen, like sculk and wardens, use these events. */
    @SubscribeEvent
    public static void onSound(VanillaGameEvent event) {
        if (event.getCause() != null && has(event.getCause(), "silent_step")) event.setCanceled(true);
    }

    /** Dark Eyes: under the ground, with no daylight reaching you. */
    static boolean darkEyes(ServerPlayer player) {
        return has(player, "dark_eyes") && player.level().dimensionType().hasSkyLight() && player.level().getBrightness(LightLayer.SKY, player.blockPosition()) == 0
                && player.getY() < player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.getBlockX(), player.getBlockZ()) - 6;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (player.getRemainingFireTicks() > 1 && !player.isInLava() && has(player, "fireproof")) player.setRemainingFireTicks(player.getRemainingFireTicks() - 1);
        if (player.tickCount % 4 == 0) {
            Fighter.bonus(player, "minecraft:generic.movement_speed", molfar("tailwind"), .1, MULTIPLY_BASE, Fighter.within(player, of(player).tailwind, 80) && has(player, "tailwind"));
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        ROOTED.clear();
        casting = hitting = healer = null;
        healed = null;
    }
}
