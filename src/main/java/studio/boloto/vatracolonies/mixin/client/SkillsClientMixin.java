package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.resources.ResourceLocation;
import net.puffish.skillsmod.client.SkillsClientMod;
import net.puffish.skillsmod.client.data.ClientCategoryData;
import net.puffish.skillsmod.client.network.packets.in.NewPointInPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.client.SkillPointToast;

import java.util.Optional;

/** A new skill point: our toast instead of the chat line. */
@Mixin(value = SkillsClientMod.class, remap = false)
public abstract class SkillsClientMixin {
    @Shadow(remap = false)
    private Optional<ClientCategoryData> getCategoryById(ResourceLocation id) {
        throw new AssertionError();
    }

    @Inject(method = "onNewPointPacket", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$toast(NewPointInPacket packet, CallbackInfo info) {
        getCategoryById(packet.getCategoryId()).filter(ClientCategoryData::hasAnySkillLeft).ifPresent(SkillPointToast::show);
        info.cancel();
    }
}
