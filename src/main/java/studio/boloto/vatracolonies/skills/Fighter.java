package studio.boloto.vatracolonies.skills;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** What one player did in the last few seconds of a fight. */
final class Fighter {
    private static final Map<Player, Fighter> ALL = new WeakHashMap<>();
    private static final int NEVER = -10000;

    int sabreTick = NEVER, sabreHits, dodgeTick = NEVER, blockTick = NEVER, killTick = NEVER, sprintTick = NEVER;
    int spearTick = NEVER, spearHits;
    UUID spearTarget;
    int knifeTick = NEVER, knifeHits, crossbowTick = NEVER, still, atTree;
    boolean lizard;
    AbstractHorse horse;
    Vec3 lastPosition;
    double speed; // blocks per tick, smoothed

    static Fighter of(Player player) {
        return ALL.computeIfAbsent(player, p -> new Fighter());
    }

    static boolean within(Player player, int since, int ticks) {
        return player.tickCount - since >= 0 && player.tickCount - since <= ticks;
    }

    /** True once per that many ticks. Saved with the player, so dying or rejoining doesn't reset it. */
    static boolean ready(ServerPlayer player, String skill, int ticks) {
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        long now = player.server.overworld().getGameTime();
        if (now < kept.getLong(skill)) return false;
        kept.putLong(skill, now + ticks);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        return true;
    }

    static void bonus(LivingEntity entity, String attribute, String skill, double amount, AttributeModifier.Operation operation, boolean on) {
        bonus(entity, attribute, skill, amount, operation, on, false);
    }

    /** Saved bonuses stay on an animal while its owner is away. */
    static void bonus(LivingEntity entity, String attribute, String skill, double amount, AttributeModifier.Operation operation, boolean on, boolean saved) {
        Attribute type = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation(attribute));
        AttributeInstance value = type == null ? null : entity.getAttribute(type);
        if (value == null) return;
        UUID id = UUID.nameUUIDFromBytes(skill.getBytes(StandardCharsets.UTF_8));
        AttributeModifier old = value.getModifier(id);
        if (on ? old != null && old.getAmount() == amount : old == null) return;
        value.removeModifier(id);
        AttributeModifier modifier = new AttributeModifier(id, skill, amount, operation);
        if (on && saved) value.addPermanentModifier(modifier);
        else if (on) value.addTransientModifier(modifier);
    }

    static void setDuration(MobEffectInstance effect, double part) {
        if (effect.isInfiniteDuration() || effect.getDuration() <= 1) return;
        ObfuscationReflectionHelper.setPrivateValue(MobEffectInstance.class, effect, (int) Math.max(1, effect.getDuration() * part), "f_19503_");
    }
}
