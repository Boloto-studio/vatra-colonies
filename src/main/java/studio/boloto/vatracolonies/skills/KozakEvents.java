package studio.boloto.vatracolonies.skills;

import net.minecraft.world.damagesource.DamageType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillCategories;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.damagesource.StunType;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener;

import java.util.*;

import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;
import static studio.boloto.vatracolonies.skills.Skills.kozak;

/** The Kozak skills that need code. The numbers are the ones on the approved tree (drafts/skill-trees/deep.py). */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class KozakEvents {
    private static final int MINUTE = 1200;
    private static final UUID LISTENER = UUID.fromString("5b0f0f64-3f3e-4a53-9a37-7f3c5d0f8a21");
    // 3600 experience is about one minute of steady fighting. A whole zombie is worth 600, stronger enemies more.
    static final float XP_ENEMY = 600;
    private static final int FULL_KILLS = 40; // kills in one place at full experience per ten minutes, a quarter after that

    private static final Map<LivingEntity, Bleeding> BLEEDING = new HashMap<>();
    private static final Map<LivingEntity, Cracked> CRACKED = new HashMap<>();
    private static final Map<Player, Deque<long[]>> KILLS = new WeakHashMap<>();
    private static boolean reflecting;
    private static LivingEntity pushed;

    private record Bleeding(ServerPlayer by, float perSecond, long until) {}
    private record Cracked(int stacks, long until) {}

    private KozakEvents() {}

    // ---- hitting -------------------------------------------------------------------------------------------------

    // Epic Knights replaces the hit of an armour-piercing weapon on armour, and of a silver one on the undead, with its own
    private static final ResourceKey<DamageType> PIERCING = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("magistuarmory", "armor_piercing"));
    private static final ResourceKey<DamageType> SILVER = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("magistuarmory", "silver"));

    /** The player who struck this blow by hand. Arrows, spells, thorns and bleeding don't count. */
    static ServerPlayer striker(DamageSource source) {
        return source.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer) && source.getDirectEntity() == player
                && (source.is(DamageTypes.PLAYER_ATTACK) || source.is(PIERCING) || source.is(SILVER)) ? player : null;
    }

    static ItemStack weapon(DamageSource source, ServerPlayer player) {
        if (source instanceof EpicFightDamageSource strike && strike.getHurtItem() != null && !strike.getHurtItem().isEmpty()) return strike.getHurtItem();
        return player.getMainHandItem();
    }

    private static float add(ServerPlayer player, String skill, float amount) {
        return Skills.has(player, kozak(skill)) ? amount : 0;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) // before Epic Fight staggers the target
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        ServerPlayer player = striker(event.getSource());
        if (player != null && player != target) event.setAmount(event.getAmount() * strike(player, target, event.getSource()));
        event.setAmount(event.getAmount() * taken(target, event.getSource()));
    }

    private static float strike(ServerPlayer player, LivingEntity target, DamageSource source) {
        Fighter fight = Fighter.of(player);
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, LivingEntityPatch.class);
        LivingEntityPatch<?> targetPatch = EpicFightCapabilities.getEntityPatch(target, LivingEntityPatch.class);
        Weapons weapon = Weapons.of(weapon(source, player));
        float harder = 1, special = 1;
        int now = player.tickCount;

        if (player.getVehicle() instanceof AbstractHorse horse) {
            harder += add(player, "in_the_saddle", .1f) + add(player, "born_rider", .1f) + add(player, "master_rider", .25f);
            if (Skills.has(player, kozak("full_gallop")) && galloping(fight, horse)) special *= 1.4f;
        }
        if (Weapons.holdsShield(player)) harder += add(player, "shield_master", .15f);
        if (Skills.has(player, kozak("answer")) && Fighter.within(player, fight.blockTick, 80)) {
            special *= 1.5f;
            later(player, () -> fight.blockTick = -10000); // everyone hit by this swing gets it
        }
        switch (weapon) {
            case SABRE -> {
                harder += add(player, "sharp_edge", .1f) + add(player, "fencer", .1f) + add(player, "sabre_master", .25f);
                if (fight.sabreTick != now) {
                    fight.sabreHits = Fighter.within(player, fight.sabreTick, 60) ? fight.sabreHits + 1 : 1;
                    fight.sabreTick = now;
                }
                if (Skills.has(player, kozak("sabre_dance")) && fight.sabreHits % 3 == 0) special *= 1.4f;
                if (Skills.has(player, kozak("hopak")) && Fighter.within(player, fight.dodgeTick, 40)) {
                    special *= 1.5f;
                    later(player, () -> fight.dodgeTick = -10000);
                }
            }
            case SPEAR -> {
                harder += add(player, "sharp_point", .2f) + add(player, "spearman", .2f) + add(player, "spear_master", .35f);
                if (Skills.has(player, kozak("running_start")) && Fighter.within(player, fight.sprintTick, 10)) special *= 1.2f;
                if (Skills.has(player, kozak("brace")) && charging(target, player)) special *= 1.25f;
                if (Skills.has(player, kozak("first_strike")) && target.getHealth() >= target.getMaxHealth()) special *= 1.4f;
                if (Skills.has(player, kozak("keep_away"))) pushed = target;
                if (Skills.has(player, kozak("pinned"))) pin(player, target, fight);
            }
            case TWO_HANDED -> {
                harder += add(player, "big_swing", .25f) + add(player, "weight_of_steel", .25f) + add(player, "sword_master", .5f);
                if (Skills.has(player, kozak("crusher")) && targetPatch != null && targetPatch.isStunned()) special *= 1.2f;
                if (Skills.has(player, kozak("harvest")) && patch != null && !patch.getCurrenltyHurtEntities().isEmpty()
                        && !patch.getCurrenltyHurtEntities().contains(target)) special *= 1.3f;
            }
            case AXE_AND_MACE -> {
                harder += add(player, "heavy_head", .25f) + add(player, "woodcutters_swing", .25f) + add(player, "bulava_master", .5f);
                if (Skills.has(player, kozak("berserker")) && player.getHealth() < player.getMaxHealth() / 2) special *= 1.25f;
            }
            default -> {}
        }
        return harder * special;
    }

    static boolean galloping(Fighter fight, AbstractHorse horse) {
        // a horse at full speed covers about 2.16 blocks a tick for each point of movement speed
        return fight.speed > horse.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) * 2.16 * .7;
    }

    /** Riding or moving at the player faster than a walk. */
    private static boolean charging(LivingEntity target, ServerPlayer player) {
        if (target.getVehicle() instanceof LivingEntity) return true;
        Vec3 motion = target instanceof ServerPlayer other ? new Vec3(0, 0, 0) : target.position().subtract(target.xo, target.yo, target.zo);
        if (target instanceof ServerPlayer other) return Fighter.within(other, Fighter.of(other).sprintTick, 5);
        Vec3 toPlayer = player.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        return motion.multiply(1, 0, 1).dot(toPlayer) > .17;
    }

    private static void pin(ServerPlayer player, LivingEntity target, Fighter fight) {
        boolean inARow = target.getUUID().equals(fight.spearTarget) && Fighter.within(player, fight.spearTick, 60);
        if (inARow && fight.spearTick == player.tickCount) return;
        fight.spearHits = inARow ? fight.spearHits + 1 : 1;
        fight.spearTarget = target.getUUID();
        fight.spearTick = player.tickCount;
        if (fight.spearHits < 3) return;
        fight.spearHits = 0;
        if (target.canChangeDimensions()) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 9, false, false), player); // not bosses
    }

    static void later(ServerPlayer player, Runnable task) {
        player.server.tell(new TickTask(player.server.getTickCount() + 1, task));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterHurt(LivingHurtEvent event) {
        pushed = null;
    }

    /** After armour: what really came off the target's health. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || event.getAmount() <= 0) return;
        float dealt = Math.min(event.getAmount(), target.getHealth());
        ServerPlayer player = striker(event.getSource());
        if (player != null && player != target) {
            Weapons weapon = Weapons.of(weapon(event.getSource(), player));
            long time = target.level().getGameTime();
            if (weapon == Weapons.SABRE && Skills.has(player, kozak("open_cut"))) {
                BLEEDING.put(target, new Bleeding(player, Math.max(.5f, dealt * .05f), time + 60));
            }
            if (weapon == Weapons.AXE_AND_MACE) {
                if (Skills.has(player, kozak("blood_for_blood"))) player.heal(dealt * .04f);
                if (Skills.has(player, kozak("cracked"))) {
                    Cracked old = CRACKED.get(target);
                    int stacks = old == null ? 1 : Math.min(6, old.stacks + 1);
                    CRACKED.put(target, new Cracked(stacks, time + 200));
                    crack(target, stacks);
                }
            }
            if (isEnemy(target, player)) {
                experience(player, weapon == Weapons.KNIFE ? Skills.PLASTUN : Skills.KOZAK, worth(target, dealt) * (weapon == Weapons.KNIFE ? PlastunEvents.hidden(target, player) : 1));
            }
        }
        if (target instanceof ServerPlayer victim) {
            if (event.getSource().getEntity() instanceof Mob) experience(victim, Skills.KOZAK, Math.min(dealt * 20, 200));
            float after = victim.getHealth() - event.getAmount(), half = victim.getMaxHealth() / 2;
            if (after > 0 && after < half && victim.getHealth() >= half && Skills.has(victim, kozak("howl"))
                    && Fighter.ready(victim, kozak("howl"), MINUTE)) howl(victim);
        }
    }

    private static void crack(LivingEntity target, int stacks) {
        Fighter.bonus(target, "minecraft:generic.armor", kozak("cracked"), -.05 * stacks, MULTIPLY_TOTAL, stacks > 0);
    }

    private static void howl(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 1.5f, .8f);
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(8), m -> isEnemy(m, player))) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2), player);
        }
    }

    static boolean isEnemy(LivingEntity target, ServerPlayer player) {
        return target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == player;
    }

    // ---- being hit -----------------------------------------------------------------------------------------------

    private static float taken(LivingEntity target, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return 1;
        float part = 1;
        if (target instanceof AbstractHorse horse && horse.getControllingPassenger() instanceof ServerPlayer rider
                && Skills.has(rider, kozak("tight_reins"))) part *= .9f;
        if (source.getEntity() != null && covered(target, source)) part *= .9f;
        if (!(target instanceof ServerPlayer player)) return part;
        if (source.getEntity() != null && Weapons.holdsShield(player)) {
            part *= 1 - add(player, "shield_wall", .08f) - add(player, "iron_skin", .08f) - add(player, "shield_master", .1f);
            if (source.is(DamageTypeTags.IS_PROJECTILE)) part *= 1 - add(player, "arrow_catcher", .15f);
        }
        if (player.getVehicle() instanceof AbstractHorse) part *= 1 - add(player, "tight_reins", .1f);
        if (player.getHealth() < player.getMaxHealth() / 3) part *= 1 - add(player, "unbroken", .25f);
        if (Skills.has(player, kozak("firm_stance")) && source instanceof EpicFightDamageSource strike
                && Weapons.of(player.getMainHandItem()) == Weapons.TWO_HANDED) {
            LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, LivingEntityPatch.class);
            if (patch != null && patch.getEntityState().getLevel() > 0) {
                strike.setImpact(strike.getImpact() * .6f);
                if (strike.getStunType() == StunType.LONG) strike.setStunType(StunType.SHORT);
            }
        }
        return part;
    }

    /** Cover: a friend with this skill and a shield is close by. */
    private static boolean covered(LivingEntity target, DamageSource source) {
        if (target instanceof Enemy) return false;
        for (Player friend : target.level().players()) {
            if (friend != target && friend != source.getEntity() && friend.distanceToSqr(target) <= 25 && Skills.has(friend, kozak("cover"))
                    && Weapons.holdsShield(friend) && isFriend(friend, target)) return true;
        }
        return false;
    }

    private static boolean isFriend(Player player, LivingEntity other) {
        if (other instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) return true;
        if (player.isAlliedTo(other)) return true;
        return other instanceof Player && player.getTeam() == null && other.getTeam() == null;
    }

    /** Bullet in the Teeth: 1 in 10 arrows and bolts can't hurt you. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().is(DamageTypeTags.IS_PROJECTILE)
                && Skills.has(player, kozak("bullet_in_the_teeth")) && player.getRandom().nextInt(10) == 0) {
            event.setCanceled(true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, .6f, 1.6f);
        }
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        event.setStrength(knockBack(event.getEntity(), event.getStrength()));
    }

    /** Also called for Epic Fight's own knockback. */
    public static float knockBack(Entity entity, float power) {
        if (entity == pushed) power *= 1.15f;
        if (Skills.has(entity, kozak("broad_shoulders")) && Weapons.holdsShield((LivingEntity) entity)) power *= .75f;
        return power;
    }

    /** Blocking with a shield. Blocking with a weapon goes through Epic Fight, see listen(). */
    @SubscribeEvent
    public static void onShield(ShieldBlockEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (Skills.has(player, kozak("firm_arm")) && player.getRandom().nextFloat() < .15f) event.setShieldTakesDamage(false);
            blocked(player, event.getDamageSource(), event.getBlockedDamage(), player.getTicksUsingItem() <= 12);
            ServerPlayer attacker = striker(event.getDamageSource());
            if (attacker != null && Skills.has(attacker, kozak("splinters")) && Weapons.of(weapon(event.getDamageSource(), attacker)) == Weapons.AXE_AND_MACE) {
                ItemStack shield = player.getUseItem().copy();
                later(player, () -> {
                    if (player.getCooldowns().isOnCooldown(shield.getItem())) player.getCooldowns().addCooldown(shield.getItem(), 150);
                });
            }
        }
    }

    private static void blocked(ServerPlayer player, DamageSource source, float amount, boolean wellTimed) {
        Fighter.of(player).blockTick = player.tickCount;
        if (wellTimed && !reflecting && amount > 0 && Skills.has(player, kozak("living_wall")) && Weapons.holdsShield(player)
                && source.getEntity() instanceof LivingEntity attacker && attacker != player) {
            reflecting = true;
            try {
                attacker.hurt(player.damageSources().thorns(player), amount);
            } finally {
                reflecting = false;
            }
        }
    }

    /** Not Dead Yet, and Loyal Friend for the horse. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (event.getEntity() instanceof ServerPlayer player && Skills.has(player, kozak("not_dead_yet"))
                && Fighter.ready(player, kozak("not_dead_yet"), 10 * MINUTE)) {
            survive(event, player, 4);
        } else if (event.getEntity() instanceof AbstractHorse horse && horse.getControllingPassenger() instanceof ServerPlayer rider
                && Skills.has(rider, kozak("loyal_friend")) && Fighter.ready(rider, kozak("loyal_friend"), 10 * MINUTE)) {
            survive(event, horse, 2);
        }
    }

    private static void survive(LivingDeathEvent event, LivingEntity entity, float health) {
        event.setCanceled(true);
        entity.setHealth(health);
        entity.clearFire();
        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 4, false, false)); // time to get away
        entity.level().playSound(null, entity.blockPosition(), SoundEvents.TOTEM_USE, entity.getSoundSource(), .7f, 1.2f);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && event.getEntity() != player) {
            Fighter.of(player).killTick = player.tickCount;
            if (isEnemy(event.getEntity(), player)) countKill(player);
        }
    }

    /** Old Charm: bad effects wear off 25% faster. */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Added event) {
        MobEffectInstance effect = event.getEffectInstance();
        if (Skills.has(event.getEntity(), kozak("old_charm")) && effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
            Fighter.setDuration(effect, .75);
        }
    }

    // ---- experience ----------------------------------------------------------------------------------------------

    private static long place(ServerPlayer player) { // about 48 blocks square
        return ((long) (player.blockPosition().getX() / 48) << 32) ^ (player.blockPosition().getZ() / 48 & 0xffffffffL);
    }

    static double worth(LivingEntity target, float dealt) {
        return XP_ENEMY * Math.pow(target.getMaxHealth() / 20, .75) * dealt / target.getMaxHealth();
    }

    static void countKill(ServerPlayer player) {
        KILLS.computeIfAbsent(player, p -> new ArrayDeque<>()).addLast(new long[]{player.level().getGameTime(), place(player)});
    }

    static void experience(ServerPlayer player, net.minecraft.resources.ResourceLocation tree, double amount) {
        long now = player.level().getGameTime(), here = place(player);
        Deque<long[]> kills = KILLS.computeIfAbsent(player, p -> new ArrayDeque<>());
        while (!kills.isEmpty() && now - kills.peekFirst()[0] > 10 * MINUTE) kills.removeFirst();
        boolean farming = kills.stream().filter(k -> k[1] == here).count() >= FULL_KILLS;
        Skills.addExperience(player, tree, (int) Math.round(farming ? amount / 4 : amount));
    }

    // ---- every few ticks -----------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Fighter fight = Fighter.of(player);
        if (player.isSprinting()) fight.sprintTick = player.tickCount;
        Vec3 here = player.position();
        if (fight.lastPosition != null) {
            double step = here.subtract(fight.lastPosition).horizontalDistance();
            fight.speed = step > 5 ? 0 : fight.speed * .7 + step * .3; // more than 5 blocks is a teleport
        }
        fight.lastPosition = here;
        if (player.tickCount % 4 != 0) return;

        Weapons weapon = Weapons.of(player.getMainHandItem());
        bonus(player, "minecraft:generic.attack_speed", "light_blade", .05, MULTIPLY_BASE, weapon == Weapons.SABRE);
        bonus(player, "minecraft:generic.attack_speed", "battle_fever", .1, MULTIPLY_BASE, weapon == Weapons.AXE_AND_MACE && Fighter.within(player, fight.killTick, 100));
        bonus(player, "epicfight:impact", "strong_grip", .15, MULTIPLY_BASE, weapon == Weapons.TWO_HANDED);
        bonus(player, "epicfight:max_strikes", "wide_arc", 2, ADDITION, weapon == Weapons.TWO_HANDED);
        bonus(player, "epicfight:armor_negation", "through_armour", 10, ADDITION, weapon == Weapons.TWO_HANDED);
        bonus(player, "epicfight:armor_negation", "dent", 10, ADDITION, weapon == Weapons.AXE_AND_MACE);
        boolean night = player.level().dimensionType().hasSkyLight() && player.level().isNight();
        bonus(player, "minecraft:generic.movement_speed", "wolf_blood", .08, MULTIPLY_BASE, night);
        wolfEyes(player, night && Skills.has(player, kozak("wolf_eyes")) || player.isCrouching() && Skills.has(player, Skills.plastun("cat_eyes")) || MolfarEvents.darkEyes(player));

        AbstractHorse horse = player.getVehicle() instanceof AbstractHorse h && h.getControllingPassenger() == player ? h : null;
        if (fight.horse != null && fight.horse != horse) saddle(fight.horse, player, false);
        if (horse != null) saddle(horse, player, true);
        fight.horse = horse;

        if (player.tickCount % 20 == 0) {
            listen(player);
            Titles.update(player);
        }
    }

    private static void bonus(ServerPlayer player, String attribute, String skill, double amount,
                              net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation operation, boolean when) {
        Fighter.bonus(player, attribute, kozak(skill), amount, operation, when && Skills.has(player, kozak(skill)));
    }

    private static void saddle(AbstractHorse horse, ServerPlayer rider, boolean on) {
        float before = horse.getMaxHealth(), health = horse.getHealth();
        Fighter.bonus(horse, "minecraft:generic.max_health", kozak("good_horse"), .25, MULTIPLY_BASE, on && Skills.has(rider, kozak("good_horse")));
        if (horse.getMaxHealth() != before && health > 0) horse.setHealth(health * horse.getMaxHealth() / before); // keep it equally wounded
        Fighter.bonus(horse, "minecraft:generic.movement_speed", kozak("oats"), .1, MULTIPLY_BASE, on && Skills.has(rider, kozak("oats")));
        Fighter.bonus(horse, "minecraft:horse.jump_strength", kozak("over_the_fence"), .15, MULTIPLY_BASE, on && Skills.has(rider, kozak("over_the_fence")));
    }

    private static void wolfEyes(ServerPlayer player, boolean on) {
        MobEffectInstance now = player.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = now != null && now.isAmbient() && !now.isVisible() && now.getDuration() <= 400;
        if (on && (now == null || ours && now.getDuration() < 300)) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false));
        } else if (!on && ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** Epic Fight has its own event list for each player, and a new one after every death. */
    private static void listen(ServerPlayer player) {
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch == null) return;
        patch.getEventListener().addEventListener(PlayerEventListener.EventType.HURT_EVENT_PRE, LISTENER, e -> {
            if (e.getResult() == AttackResult.ResultType.BLOCKED) {
                blocked(player, e.getDamageSource(), e.getAmount(), e.isParried());
            }
        });
    }

    /** Called when Epic Fight is about to take stamina for a skill. */
    public static float stamina(Player player, Skill skill, float amount) {
        if (!(player instanceof ServerPlayer)) return amount;
        if (skill.getCategory() == SkillCategories.DODGE) {
            Fighter.of(player).dodgeTick = player.tickCount;
            if (Skills.has(player, kozak("nimble"))) amount *= .85f;
            if (Skills.has(player, Skills.plastun("slippery"))) amount *= .85f;
        } else if (skill.getCategory() == SkillCategories.GUARD && Skills.has(player, kozak("firm_arm"))) {
            return amount * .85f;
        }
        return amount;
    }

    /** Bleeding and cracked armour on enemies. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BLEEDING.isEmpty() && CRACKED.isEmpty()) return;
        for (LivingEntity target : List.copyOf(BLEEDING.keySet())) {
            Bleeding cut = BLEEDING.get(target);
            long left = cut.until - target.level().getGameTime();
            if (!target.isAlive() || target.isRemoved() || left < 0) {
                BLEEDING.remove(target);
            } else if (left % 20 == 0 && left < 60) {
                int invulnerable = target.invulnerableTime;
                target.invulnerableTime = 0;
                target.setLastHurtByPlayer(cut.by);
                target.hurt(target.damageSources().magic(), cut.perSecond);
                target.invulnerableTime = invulnerable;
            }
        }
        for (LivingEntity target : List.copyOf(CRACKED.keySet())) {
            if (target.isRemoved() || CRACKED.get(target).until <= target.level().getGameTime()) {
                CRACKED.remove(target);
                crack(target, 0);
            }
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        BLEEDING.clear();
        CRACKED.clear();
    }
}
