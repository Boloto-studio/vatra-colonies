package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.world.level.entity.EntitySectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import studio.boloto.vatracolonies.client.OldWorlds;

import java.util.function.Consumer;

/**
 * Valkyrien Skies makes every client world listen for ships that load and never stops listening, so each world the player has left
 * stayed in memory with all its chunks. The world now owns its listener and Valkyrien Skies only holds it weakly.
 * setLevel is added by Valkyrien Skies' own mixin, which has to be applied first: hence the priority.
 */
@Mixin(value = EntitySectionStorage.class, priority = 1500)
public abstract class EntitySectionStorageMixin {
    @Unique
    private Consumer<Object> vatracolonies$shipListener;

    @ModifyArg(method = "setLevel", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lorg/valkyrienskies/core/impl/hooks/VSEvents$ShipLoadEventClient$Companion;on(Ljava/util/function/Consumer;)Lorg/valkyrienskies/core/impl/networking/RegisteredHandler;"))
    private Consumer<Object> vatracolonies$listenWeakly(final Consumer<Object> listener) {
        this.vatracolonies$shipListener = listener;
        return OldWorlds.weak(listener);
    }
}
