package studio.boloto.vatracolonies.mixin;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.core.network.messages.server.colony.building.worker.AddRemoveRecipeMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.skills.MaisterEvents;

/** A player can only teach a citizen what they can make themselves. */
@Mixin(value = AddRemoveRecipeMessage.class, remap = false)
public class AddRemoveRecipeMessageMixin {
    @Shadow private boolean remove;
    @Shadow private IRecipeStorage storage;

    @Inject(method = "onExecute(Lnet/minecraftforge/network/NetworkEvent$Context;ZLcom/minecolonies/api/colony/IColony;Lcom/minecolonies/api/colony/buildings/IBuilding;)V", at = @At("HEAD"), cancellable = true)
    private void vatra$needsMaister(NetworkEvent.Context context, boolean server, IColony colony, IBuilding building, CallbackInfo info) {
        ServerPlayer player = context.getSender();
        if (!remove && storage != null && player != null && MaisterEvents.refuses(player, storage.getPrimaryOutput())) info.cancel();
    }
}
