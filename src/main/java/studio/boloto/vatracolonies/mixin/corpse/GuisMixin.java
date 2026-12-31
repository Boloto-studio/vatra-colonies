package studio.boloto.vatracolonies.mixin.corpse;

import de.maxhenkel.corpse.entities.CorpseEntity;
import de.maxhenkel.corpse.gui.Guis;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.body.BodyItems;

/** Dead bodies and the list of past deaths open our own screen. The corpse mod's two are never opened any more. */
@Mixin(value = Guis.class, remap = false)
public abstract class GuisMixin {
    @Inject(method = {"openCorpseGUI(Lnet/minecraft/server/level/ServerPlayer;Lde/maxhenkel/corpse/entities/CorpseEntity;ZZ)V",
            "openAdditionalItems(Lnet/minecraft/server/level/ServerPlayer;Lde/maxhenkel/corpse/entities/CorpseEntity;ZZ)V"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void vatra$ours(ServerPlayer player, CorpseEntity corpse, boolean editable, boolean history, CallbackInfo ci) {
        BodyItems.open(player, corpse, editable, history);
        ci.cancel();
    }
}
