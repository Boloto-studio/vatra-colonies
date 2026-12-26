package studio.boloto.vatracolonies.mixin.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.client.SpellCosts;
import studio.boloto.vatracolonies.skills.MolfarEvents;

/** Molfar: cheaper and faster spells, and spells paid with health. */
@Mixin(value = AbstractSpell.class, remap = false)
public class AbstractSpellMixin {
    @Redirect(method = "canBeCastedBy", at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;getManaCost(I)I"))
    private int vatra$needed(AbstractSpell spell, int level, int spellLevel, CastSource source, MagicData data, Player player) {
        return MolfarEvents.needed(player, spell, spell.getManaCost(level));
    }

    /** Only on the player's own screen: the price in tooltips and the check before using a staff. */
    @Inject(method = "getManaCost", at = @At("RETURN"), cancellable = true)
    private void vatra$shown(int level, CallbackInfoReturnable<Integer> result) {
        if (FMLEnvironment.dist == Dist.CLIENT) result.setReturnValue(SpellCosts.shown((AbstractSpell) (Object) this, result.getReturnValue()));
    }

    @Inject(method = "getEffectiveCastTime", at = @At("RETURN"), cancellable = true)
    private void vatra$castTime(int level, LivingEntity entity, CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(MolfarEvents.castTime(entity, (AbstractSpell) (Object) this, result.getReturnValue()));
    }

    @Inject(method = "castSpell", at = @At("HEAD"))
    private void vatra$start(Level world, int level, ServerPlayer player, CastSource source, boolean cooldown, CallbackInfo info) {
        MolfarEvents.castStarts(player);
    }

    @Inject(method = "castSpell", at = @At("RETURN"))
    private void vatra$end(Level world, int level, ServerPlayer player, CastSource source, boolean cooldown, CallbackInfo info) {
        MolfarEvents.castEnds(player, (AbstractSpell) (Object) this);
    }
}
