package studio.boloto.vatracolonies.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.InclusiveRange;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.SpawnData;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.world.FiniteSpawner;

/** Spawners send a limited number of waves, whatever the light, and then break. The number left is saved in the spawner. */
@Mixin(value = BaseSpawner.class, remap = false)
public class BaseSpawnerMixin implements FiniteSpawner {
    /** Waves. -1: hasn't made anything yet, so its number isn't picked. */
    @Unique private int vatra$left = -1;
    @Unique private boolean vatra$endless, vatra$wave;

    @Override
    public boolean vatra$isOut() {
        return vatra$left == 0 && !vatra$endless && FiniteSpawner.enabled();
    }

    // serverTick
    @Inject(method = "m_151311_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$out(ServerLevel level, BlockPos pos, CallbackInfo info) {
        vatra$wave = false;
        if (!vatra$isOut()) return;
        vatra$break(level, pos); // one that went out before spawners broke by themselves
        info.cancel();
    }

    @Inject(method = "m_151311_", at = @At("RETURN"), remap = false)
    private void vatra$endOfWave(ServerLevel level, BlockPos pos, CallbackInfo info) {
        if (!vatra$wave) return;
        vatra$wave = false;
        if (vatra$left < 0) vatra$left = FiniteSpawner.pick(level.random);
        vatra$left--;
        level.blockEntityChanged(pos); // or the count is lost when the area unloads
        if (vatra$left == 0) vatra$break(level, pos);
    }

    @Unique
    private void vatra$break(ServerLevel level, BlockPos pos) {
        if (FiniteSpawner.at(level, pos) != this) return; // in a minecart
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, 0.7f);
        level.destroyBlock(pos, false);
    }

    // ServerLevel.tryAddFreshEntityWithPassengers
    @Redirect(method = "m_151311_", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;m_8860_(Lnet/minecraft/world/entity/Entity;)Z"), remap = false)
    private boolean vatra$count(ServerLevel level, Entity entity, ServerLevel sameLevel, BlockPos pos) {
        if (!level.tryAddFreshEntityWithPassengers(entity)) return false;
        if (!vatra$endless && FiniteSpawner.enabled()) vatra$wave = true;
        return true;
    }

    // SpawnPlacements.checkSpawnRules: too bright for this monster
    @Redirect(method = "m_151311_", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/SpawnPlacements;m_217074_(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)Z"), remap = false)
    private boolean vatra$anyLight(EntityType<?> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return SpawnPlacements.checkSpawnRules((EntityType<Entity>) type, level, reason, pos, random)
                || vatra$ignoresLight() && !type.getCategory().isFriendly() && level.getDifficulty() != Difficulty.PEACEFUL;
    }

    // InclusiveRange.isValueInRange: the light limits some dungeons give their spawners
    @Redirect(method = "m_151311_", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/InclusiveRange;m_184578_(Ljava/lang/Comparable;)Z"), remap = false)
    private boolean vatra$anyLimit(InclusiveRange<Integer> range, Comparable<?> light) {
        return vatra$ignoresLight() || range.isValueInRange((Integer) light);
    }

    @Redirect(method = "m_151311_", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/event/ForgeEventFactory;checkSpawnPositionSpawner(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/world/level/SpawnData;Lnet/minecraft/world/level/BaseSpawner;)Z", remap = false), remap = false)
    private boolean vatra$anyBrightness(Mob mob, ServerLevelAccessor level, MobSpawnType reason, SpawnData data, BaseSpawner spawner) {
        if (ForgeEventFactory.checkSpawnPositionSpawner(mob, level, reason, data, spawner)) return true;
        // Monsters also refuse a bright place themselves. If that wasn't the reason, the refusal stands.
        return vatra$ignoresLight() && !mob.getType().getCategory().isFriendly() && data.getCustomSpawnRules().isEmpty()
                && !mob.checkSpawnRules(level, reason) && mob.checkSpawnObstruction(level);
    }

    @Unique
    private boolean vatra$ignoresLight() {
        return !vatra$endless && FiniteSpawner.ignoresLight();
    }

    // clientTick: no flame and no spinning creature, only a little smoke
    @Inject(method = "m_151319_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$smoke(Level level, BlockPos pos, CallbackInfo info) {
        if (!vatra$isOut()) return;
        if (level.random.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + level.random.nextDouble(), pos.getY() + level.random.nextDouble(), pos.getZ() + level.random.nextDouble(), 0, 0, 0);
        }
        info.cancel();
    }

    // getOrCreateDisplayEntity
    @Inject(method = "m_253067_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$empty(Level level, RandomSource random, BlockPos pos, CallbackInfoReturnable<Entity> result) {
        if (vatra$isOut()) result.setReturnValue(null);
    }

    // setEntityId: a spawn egg used on it, or a structure being built
    @Inject(method = "m_253197_", at = @At("TAIL"), remap = false)
    private void vatra$refill(EntityType<?> type, Level level, RandomSource random, BlockPos pos, CallbackInfo info) {
        vatra$left = -1;
    }

    // load
    @Inject(method = "m_151328_", at = @At("TAIL"), remap = false)
    private void vatra$load(Level level, BlockPos pos, CompoundTag tag, CallbackInfo info) {
        vatra$left = tag.contains(LEFT) ? tag.getInt(LEFT) : tag.contains(OLD_LEFT) ? Math.min(7, (tag.getInt(OLD_LEFT) + 3) / 4) : -1;
        vatra$endless = tag.getBoolean(ENDLESS);
    }

    // save
    @Inject(method = "m_186381_", at = @At("RETURN"), remap = false)
    private void vatra$save(CompoundTag tag, CallbackInfoReturnable<CompoundTag> result) {
        if (vatra$left >= 0) tag.putInt(LEFT, vatra$left);
        if (vatra$endless) tag.putBoolean(ENDLESS, true);
    }
}
