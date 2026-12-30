package studio.boloto.vatracolonies.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.VatraColonies;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;

import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;
import static studio.boloto.vatracolonies.skills.Skills.plastun;

/** The Plastun skills that need code. The numbers are the ones on the approved tree (drafts/skill-trees/deep.py). */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class PlastunEvents {
    private static final int MINUTE = 1200;
    private static final int XP_HUNT = 300;
    /** Shots come slower than blows, can miss and use up arrows. */
    private static final double XP_SHOT = 1.5;
    private static final String SHOT = "vatra.shot", DOWN = "vatra.down";
    private static final TagKey<EntityType<?>> FOREST_FOLK = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("vatra", "forest_folk"));
    private static final TagKey<net.minecraft.world.level.biome.Biome> CONIFEROUS = TagKey.create(Registries.BIOME, new ResourceLocation("forge", "is_coniferous"));
    private static final Method LOAD = ObfuscationReflectionHelper.findMethod(CrossbowItem.class, "m_40859_", LivingEntity.class, ItemStack.class);
    private static final Method PICKUP = ObfuscationReflectionHelper.findMethod(AbstractArrow.class, "m_7941_");

    private static final Map<LivingEntity, Poison> POISONED = new HashMap<>();
    private static final Map<LivingEntity, Marked> MARKED = new WeakHashMap<>();
    private static final Map<Player, Integer> HIDDEN = new WeakHashMap<>(); // until this player tick no enemy can pick them
    private static LivingEntity halfArmour;
    /** Set by PlayerPatchMixin while an off-hand hit lands. */
    public static boolean offHand;

    private record Poison(ServerPlayer by, long start, long until, boolean own) {}
    private record Marked(ServerPlayer by, long until) {}

    private PlastunEvents() {}

    // ---- shots ---------------------------------------------------------------------------------------------------

    /** Our note on an arrow: the weapon, where it was fired and whether the bow was fully drawn. Null if a player didn't shoot it. */
    private static CompoundTag shot(DamageSource source) {
        return source.getDirectEntity() instanceof AbstractArrow arrow && source.getEntity() instanceof ServerPlayer
                && arrow.getPersistentData().contains(SHOT) ? arrow.getPersistentData().getCompound(SHOT) : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) // Epic Fight sets piercing first
    public static void onShoot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || event.getLevel().isClientSide || !(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || !(arrow.getOwner() instanceof ServerPlayer player) || player instanceof FakePlayer || arrow.getPersistentData().contains(SHOT)) return;
        CompoundTag note = new CompoundTag();
        note.putBoolean("crossbow", arrow.shotFromCrossbow());
        note.putBoolean("full", arrow.isCritArrow());
        note.putDouble("x", arrow.getX());
        note.putDouble("y", arrow.getY());
        note.putDouble("z", arrow.getZ());
        arrow.getPersistentData().put(SHOT, note);
        reveal(player);
        if (arrow.shotFromCrossbow() && Skills.has(player, plastun("skewer"))) arrow.setPierceLevel((byte) (arrow.getPierceLevel() + 1));
        // arrows that can't be picked up were free anyway (Infinity, Multishot, creative)
        if (arrow.pickup == AbstractArrow.Pickup.ALLOWED && Skills.has(player, plastun("full_quiver")) && player.getRandom().nextInt(3) == 0) {
            try {
                ItemStack back = ((ItemStack) PICKUP.invoke(arrow)).copy();
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                KozakEvents.later(player, () -> give(player, back)); // the bow takes its arrow right after this
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private static float add(LivingEntity player, String skill, float amount) {
        return Skills.has(player, plastun(skill)) ? amount : 0;
    }

    // ---- hitting -------------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (target.level().isClientSide) return;
        CompoundTag shot = shot(source);
        ServerPlayer player = shot != null ? (ServerPlayer) source.getEntity() : KozakEvents.striker(source);
        if (player != null && player != target) event.setAmount(event.getAmount() * strike(player, target, source, shot));

        ServerPlayer owner = source.getEntity() instanceof Animal pet ? owner(pet) : null;
        if (owner != null && owner != target) {
            float harder = 1 + add(owner, "friend_of_wolves", .15f) + add(owner, "pack_leader", .2f) + add(owner, "beast_master", .35f);
            Marked marked = MARKED.get(target);
            if (marked != null && marked.by == owner && marked.until >= target.level().getGameTime()) harder *= 1 + add(owner, "together", .3f);
            event.setAmount(event.getAmount() * harder);
        }

        Poison poison = POISONED.get(target);
        if (poison != null && !poison.own && source.getEntity() == null && source.is(DamageTypes.MAGIC) && event.getAmount() <= 1
                && target.hasEffect(MobEffects.POISON)) event.setAmount(event.getAmount() * (1 + add(poison.by, "strong_brew", .5f)));
        if (source.getEntity() instanceof LivingEntity attacker && POISONED.containsKey(attacker)
                && Skills.has(POISONED.get(attacker).by, plastun("shaky_hands"))) event.setAmount(event.getAmount() * .9f);
    }

    private static float strike(ServerPlayer player, LivingEntity target, DamageSource source, CompoundTag shot) {
        Fighter fight = Fighter.of(player);
        ItemStack held = KozakEvents.weapon(source, player);
        boolean knife = shot == null && Weapons.of(held) == Weapons.KNIFE;
        boolean forest = isForest(player);
        float all = 1 + add(player, "lisovyk", .15f) + (forest ? add(player, "home_ground", .1f) : 0), harder = 1, special = 1;
        if (shot != null || knife) all += add(player, "steady_hand", .05f) + add(player, "hawk", .1f);

        if (shot != null) {
            boolean crossbow = shot.getBoolean("crossbow");
            double far = target.position().distanceTo(new Vec3(shot.getDouble("x"), shot.getDouble("y"), shot.getDouble("z")));
            if (crossbow) {
                harder += add(player, "heavy_bolt", .25f) + add(player, "crossbowman", .25f) + add(player, "crossbow_master", .5f);
                if (far < 8) special *= 1 + add(player, "point_blank", .25f);
                fight.crossbowTick = player.tickCount;
            } else {
                harder += add(player, "strong_draw", .1f) + add(player, "archer", .1f) + add(player, "bow_master", .25f);
                if (far > 30) special *= 1 + add(player, "long_shot", .25f);
                if (Skills.has(player, plastun("marked_target"))) target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false), player);
                if (shot.getBoolean("full") && Skills.has(player, plastun("eye_of_the_eagle"))) {
                    halfArmour = target;
                    halfArmour(target, true);
                }
            }
        }
        if (knife) {
            harder += add(player, "sharp_knife", .1f) + add(player, "knife_fighter", .1f) + add(player, "knife_master", .15f);
            if (offHand) special *= 1 + add(player, "other_hand", .15f);
            Vec3 toPlayer = player.position().subtract(target.position()).multiply(1, 0, 1).normalize();
            if (Vec3.directionFromRotation(0, target.yBodyRot).dot(toPlayer) < -.4) special *= 1 + add(player, "back_stab", .4f);
            if (fight.knifeTick != player.tickCount) {
                fight.knifeHits = Fighter.within(player, fight.knifeTick, 60) ? Math.min(5, fight.knifeHits + 1) : 1;
                fight.knifeTick = player.tickCount;
            }
        }
        if (poisoned(target)) special *= 1 + add(player, "weakened", .1f) + add(player, "poison_master", .15f);
        if (unaware(target, player)) {
            if (Skills.has(player, plastun("shadow_master"))) special *= 2.5f;
            else special *= 1 + add(player, "ambush", .5f);
            if (Skills.has(player, plastun("roots")) && target.canChangeDimensions()) { // not bosses
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9, false, false), player);
            }
        }
        if (shot != null || knife) {
            boolean always = Skills.has(player, plastun("black_arrow"));
            if (always || Skills.has(player, plastun("poisoned_tip")) && player.getRandom().nextInt(5) == 0) poison(player, target, always);
        }
        if (Skills.has(player, plastun("together"))) MARKED.put(target, new Marked(player, target.level().getGameTime() + 100));
        reveal(player);
        return all * harder * special;
    }

    /** An enemy that isn't after this player and wasn't just hit by them. */
    private static boolean unaware(LivingEntity target, ServerPlayer player) {
        return target instanceof Mob mob && mob.getTarget() != player && mob.getLastHurtByMob() != player && mob.getHealth() > 0;
    }

    /** Extra experience for a hit from hiding. */
    static double hidden(LivingEntity target, ServerPlayer player) {
        return unaware(target, player) ? 1.25 : 1;
    }

    private static void halfArmour(LivingEntity target, boolean on) {
        Fighter.bonus(target, "minecraft:generic.armor", plastun("eye_of_the_eagle"), -.5, MULTIPLY_TOTAL, on);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        restoreArmour();
        if (event.getAmount() <= 0) return;
        CompoundTag shot = shot(event.getSource());
        if (shot != null && event.getSource().getEntity() instanceof ServerPlayer player && KozakEvents.isEnemy(target, player)) {
            double far = target.position().distanceTo(new Vec3(shot.getDouble("x"), shot.getDouble("y"), shot.getDouble("z")));
            KozakEvents.experience(player, Skills.PLASTUN, KozakEvents.worth(target, Math.min(event.getAmount(), target.getHealth()))
                    * XP_SHOT * (far > 30 ? 1.25 : 1) * hidden(target, player));
        }
        if (target instanceof ServerPlayer player && Skills.has(player, plastun("smoke"))) {
            float after = player.getHealth() - event.getAmount();
            if (after > 0 && after < player.getMaxHealth() * .3f && Fighter.ready(player, plastun("smoke"), 2 * MINUTE)) {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 100, 0, false, false));
                hide(player, 100);
                player.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 40, .6, .8, .6, .02);
                player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .7f, .8f);
            }
        }
    }

    private static void restoreArmour() {
        if (halfArmour != null) halfArmour(halfArmour, false);
        halfArmour = null;
    }

    // ---- poison --------------------------------------------------------------------------------------------------

    private static boolean poisoned(LivingEntity target) {
        return POISONED.containsKey(target) || target.hasEffect(MobEffects.POISON);
    }

    private static void poison(ServerPlayer player, LivingEntity target, boolean undeadToo) {
        MobEffectInstance effect = new MobEffectInstance(MobEffects.POISON, 100);
        boolean normal = target.canBeAffected(effect);
        if (!normal && !undeadToo) return;
        long now = target.level().getGameTime();
        Poison old = POISONED.get(target);
        if (normal) target.addEffect(effect, player);
        POISONED.put(target, new Poison(player, old != null ? old.start : now, now + 100, !normal));
        Fighter.bonus(target, "minecraft:generic.movement_speed", plastun("heavy_legs"), -.15, MULTIPLY_TOTAL, Skills.has(player, plastun("heavy_legs")));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        restoreArmour();
        for (LivingEntity target : List.copyOf(POISONED.keySet())) {
            Poison poison = POISONED.get(target);
            long now = target.level().getGameTime();
            if (!target.isAlive() || target.isRemoved() || poison.until <= now) {
                POISONED.remove(target);
                Fighter.bonus(target, "minecraft:generic.movement_speed", plastun("heavy_legs"), 0, MULTIPLY_TOTAL, false);
            } else if ((now - poison.start) % 25 == 24) {
                target.setLastHurtByPlayer(poison.by);
                if (poison.own && target.getHealth() > 1) { // the game's own poison skips the undead
                    int invulnerable = target.invulnerableTime;
                    target.invulnerableTime = 0;
                    target.hurt(target.damageSources().magic(), 1 + add(poison.by, "strong_brew", .5f));
                    target.invulnerableTime = invulnerable;
                    ((ServerLevel) target.level()).sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY(.6), target.getZ(), 5, .3, .4, .3, .02);
                }
            }
        }
    }

    /** Antidote and Herbalist. */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MobEffectInstance effect = event.getEffectInstance();
        if (effect.getEffect() == MobEffects.POISON && Skills.has(player, plastun("antidote"))) Fighter.setDuration(effect, .5);
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof PotionItem && player.getUseItemRemainingTicks() <= 1
                && Skills.has(player, plastun("herbalist"))) Fighter.setDuration(effect, 1.25);
    }

    // ---- hunting, crafting, crossbow -----------------------------------------------------------------------------

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Animal animal) || owner(animal) != null || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !Skills.has(player, plastun("hunter"))) return;
        Set<net.minecraft.world.item.Item> done = new HashSet<>();
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            FoodProperties food = stack.getFoodProperties(null);
            if ((food != null && food.isMeat() || stack.is(Tags.Items.LEATHER) || stack.is(Items.RABBIT_HIDE)) && done.add(stack.getItem())) stack.grow(1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (event.getEntity() instanceof Animal animal && !animal.isBaby() && owner(animal) == null && !KozakEvents.isEnemy(animal, player)) {
            KozakEvents.countKill(player);
            KozakEvents.experience(player, Skills.PLASTUN, XP_HUNT);
        }
        CompoundTag shot = shot(event.getSource());
        if (shot != null && shot.getBoolean("crossbow") && Skills.has(player, plastun("next_one"))) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack crossbow = player.getItemInHand(hand);
                if (crossbow.getItem() instanceof CrossbowItem && !CrossbowItem.isCharged(crossbow) && Fighter.ready(player, plastun("next_one"), 100)) {
                    try {
                        if ((boolean) LOAD.invoke(null, player, crossbow)) {
                            CrossbowItem.setCharged(crossbow, true);
                            player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, 1, 1.2f);
                        }
                    } catch (IllegalAccessException | InvocationTargetException e) {
                        throw new IllegalStateException(e);
                    }
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getCrafting().is(ItemTags.ARROWS) && Skills.has(player, plastun("fletcher"))) {
            give(player, event.getCrafting().copyWithCount(2));
        }
    }

    // ---- tamed animals -------------------------------------------------------------------------------------------

    /** The online owner of a tamed animal. Dragons are strong enough already, so they have none here. */
    private static ServerPlayer owner(LivingEntity entity) {
        if (!(entity instanceof Animal) || !(entity instanceof OwnableEntity pet) || pet.getOwnerUUID() == null || entity.getServer() == null) return null;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (id != null && id.getNamespace().equals("iceandfire") && id.getPath().contains("dragon")) return null;
        return entity.getServer().getPlayerList().getPlayer(pet.getOwnerUUID());
    }

    private static boolean isDown(LivingEntity entity) {
        return entity instanceof Animal && entity.getPersistentData().contains(DOWN);
    }

    @SubscribeEvent
    public static void onAnimalTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Animal animal) || animal.level().isClientSide || (animal.tickCount + animal.getId()) % 20 != 0) return;
        if (isDown(animal)) {
            if (animal.level().getGameTime() >= animal.getPersistentData().getLong(DOWN)) {
                animal.getPersistentData().remove(DOWN);
                animal.setHealth(animal.getMaxHealth() * .3f);
                sit(animal, false);
            } else {
                sit(animal, true);
                forget(animal);
            }
        }
        ServerPlayer owner = owner(animal);
        if (owner == null) return;
        float before = animal.getMaxHealth();
        Fighter.bonus(animal, "minecraft:generic.max_health", plastun("thick_fur"), .25, MULTIPLY_BASE, Skills.has(owner, plastun("thick_fur")), true);
        if (animal.getMaxHealth() != before && animal.getHealth() > 0) animal.setHealth(animal.getHealth() * animal.getMaxHealth() / before);
        Fighter.bonus(animal, "minecraft:generic.movement_speed", plastun("fast_paws"), .15, MULTIPLY_BASE, Skills.has(owner, plastun("fast_paws")), true);
        if (animal instanceof Wolf && !isDown(animal) && animal.level() == owner.level() && Skills.has(owner, plastun("good_nose"))) {
            for (Mob enemy : animal.level().getEntitiesOfClass(Mob.class, animal.getBoundingBox().inflate(12), m -> KozakEvents.isEnemy(m, owner))) {
                enemy.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
            }
        }
    }

    private static void sit(Animal animal, boolean down) {
        if (animal instanceof TamableAnimal pet) {
            pet.setOrderedToSit(down);
            pet.setInSittingPose(down);
        }
        if (down) {
            animal.setTarget(null);
            animal.getNavigation().stop();
            animal.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 9, false, false));
        }
    }

    /** Everyone around stops chasing this one. */
    private static void forget(LivingEntity entity) {
        for (Mob mob : entity.level().getEntitiesOfClass(Mob.class, entity.getBoundingBox().inflate(32), m -> m.getTarget() == entity)) mob.setTarget(null);
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) return;
        ServerPlayer owner = owner(entity);
        if (owner != null && Skills.has(owner, plastun("good_food"))) event.setAmount(event.getAmount() * 2);
        if (Skills.has(entity, plastun("green_medicine")) && isForest(entity)) event.setAmount(event.getAmount() * 1.15f);
    }

    /** Never Alone: lie down for a minute instead of dying. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPetDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ServerPlayer owner = owner(event.getEntity());
        if (owner == null || !Skills.has(owner, plastun("never_alone")) || !(event.getEntity() instanceof Animal animal)) return;
        event.setCanceled(true);
        animal.setHealth(1);
        animal.clearFire();
        animal.getPersistentData().putLong(DOWN, animal.level().getGameTime() + MINUTE);
        sit(animal, true);
        forget(animal);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        if (isDown(event.getEntity()) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    // ---- hiding --------------------------------------------------------------------------------------------------

    private static void hide(ServerPlayer player, int ticks) {
        HIDDEN.put(player, player.tickCount + ticks);
        forget(player);
    }

    /** Attacking gives you away. */
    private static void reveal(ServerPlayer player) {
        HIDDEN.remove(player);
        Fighter fight = Fighter.of(player);
        fight.still = 0;
        if (fight.lizard) player.removeEffect(MobEffects.INVISIBILITY);
        fight.lizard = false;
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewTarget();
        if (target == null || target.level().isClientSide) return;
        if (isDown(target)) event.setCanceled(true);
        if (!(target instanceof ServerPlayer player)) return;
        Integer until = HIDDEN.get(player);
        if (until != null && player.tickCount <= until && player.tickCount > until - 200) event.setCanceled(true);
        LivingEntity animal = event.getEntity();
        if (animal.getType().is(FOREST_FOLK) && animal.getLastHurtByMob() != player && Skills.has(player, plastun("known_here"))) event.setCanceled(true);
    }

    static boolean isForest(LivingEntity entity) {
        var biome = entity.level().getBiome(entity.blockPosition());
        return biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(CONIFEROUS);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Fighter fight = Fighter.of(player);
        fight.still = player.isCrouching() && fight.speed < .003 && !player.swinging && player.getVehicle() == null ? fight.still + 1 : 0;
        if (player.tickCount % 4 == 0) {
            boolean lizard = fight.still >= 60 && Skills.has(player, plastun("lizard_in_the_grass"));
            if (lizard) {
                if (!fight.lizard) hide(player, 10);
                HIDDEN.put(player, player.tickCount + 10);
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, true, false, false));
                fight.lizard = true;
            } else if (fight.lizard) reveal(player);

            boolean knife = Weapons.of(player.getMainHandItem()) == Weapons.KNIFE;
            int row = Fighter.within(player, fight.knifeTick, 60) ? fight.knifeHits : 0;
            bonus(player, "minecraft:generic.attack_speed", "quick_hand", .05, MULTIPLY_BASE, knife);
            bonus(player, "minecraft:generic.attack_speed", "flurry", .03 * row, MULTIPLY_BASE, knife && row > 0);
            bonus(player, "epicfight:armor_negation", "thin_blade", 10, ADDITION, knife);
        }
        if (player.tickCount % 20 == 0) {
            boolean forest = isForest(player);
            // a new modifier only counts on top of the ones for everywhere, see build_deep.py
            bonus(player, "puffish_attributes:stealth", "green_cloak", .2, MULTIPLY_BASE, forest || Skills.has(player, plastun("lisovyk")));
            bonus(player, "minecraft:generic.movement_speed", "old_trails", .08, MULTIPLY_BASE, forest && player.isSprinting());
        }
        betweenTheTrees(player, fight);
    }

    private static void bonus(ServerPlayer player, String attribute, String skill, double amount, AttributeModifier.Operation operation, boolean when) {
        Fighter.bonus(player, attribute, plastun(skill), amount, operation, when && Skills.has(player, plastun(skill)));
    }

    // ---- Between the Trees ---------------------------------------------------------------------------------------

    /** Sneak against a trunk for a second to step out of the tree you're looking towards. */
    private static void betweenTheTrees(ServerPlayer player, Fighter fight) {
        if (!player.isCrouching() || player.swinging || !Skills.has(player, plastun("between_the_trees")) || !touchesTree(player)) {
            fight.atTree = 0;
            return;
        }
        if (++fight.atTree != 20) return;
        Vec3 to = otherTree(player);
        if (to == null || !Fighter.ready(player, plastun("between_the_trees"), MINUTE)) return;
        for (int i = 0; i < 2; i++) {
            player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1, player.getZ(), 25, .4, .7, .4, 0);
            player.level().playSound(null, player.blockPosition(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 1.2f, .8f);
            if (i == 0) {
                player.teleportTo(to.x, to.y, to.z);
                player.fallDistance = 0;
            }
        }
    }

    private static boolean touchesTree(ServerPlayer player) {
        AABB around = player.getBoundingBox().inflate(.3, 0, .3);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(around.minX, player.getY() + .5, around.minZ), BlockPos.containing(around.maxX, player.getY() + .5, around.maxZ))) {
            if (trunk(player.serverLevel(), pos.getX(), pos.getZ()) != null) return true;
        }
        return false;
    }

    /** The lowest log of a tree growing in this column, or null. A log on soil with at least three logs of height is a tree. */
    private static BlockPos trunk(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, 0, z);
        if (!level.hasChunkAt(pos)) return null;
        pos.setY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1);
        int height = 0;
        while (level.getBlockState(pos).is(BlockTags.LOGS)) {
            height++;
            pos.move(0, -1, 0);
        }
        var ground = level.getBlockState(pos);
        // Dynamic Trees grow from their own "rooty" soil
        boolean soil = ground.is(BlockTags.DIRT) || ForgeRegistries.BLOCKS.getKey(ground.getBlock()).getPath().startsWith("rooty_");
        return height >= 3 && soil ? pos.above().immutable() : null;
    }

    private static Vec3 otherTree(ServerPlayer player) {
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot()), best = null;
        double bestScore = 0;
        BlockPos from = player.blockPosition();
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -30; dz <= 30; dz++) {
                double far = Math.sqrt(dx * dx + dz * dz);
                if (far < 5 || far > 30) continue;
                double straight = (dx * look.x + dz * look.z) / far;
                double score = far * (straight - .7); // roughly ahead, and the further the better
                if (straight < .8 || score <= bestScore) continue;
                BlockPos trunk = trunk(player.serverLevel(), from.getX() + dx, from.getZ() + dz);
                if (trunk == null || Math.abs(trunk.getY() - from.getY()) > 15) continue;
                Vec3 spot = besideTree(player, trunk, look);
                if (spot == null) continue;
                best = spot;
                bestScore = score;
            }
        }
        return best;
    }

    private static Vec3 besideTree(ServerPlayer player, BlockPos trunk, Vec3 look) {
        List<BlockPos> spots = new ArrayList<>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = -1; y <= 1; y++) if (x != 0 || z != 0) spots.add(new BlockPos(x, y, z));
        // close to the trunk, on the far side
        spots.sort(Comparator.comparingDouble(s -> s.distSqr(BlockPos.ZERO) - (s.getX() * look.x + s.getZ() * look.z)));
        for (BlockPos spot : spots) {
            BlockPos feet = trunk.offset(spot);
            Vec3 at = Vec3.atBottomCenterOf(feet);
            if (player.level().getBlockState(feet.below()).isFaceSturdy(player.level(), feet.below(), net.minecraft.core.Direction.UP)
                    && player.level().getFluidState(feet).isEmpty()
                    && player.level().noCollision(player, player.getDimensions(Pose.STANDING).makeBoundingBox(at))) return at;
        }
        return null;
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        POISONED.clear();
        halfArmour = null;
    }
}
