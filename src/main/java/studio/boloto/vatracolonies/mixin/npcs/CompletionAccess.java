package studio.boloto.vatracolonies.mixin.npcs;

import noppes.npcs.packets.server.SPacketQuestCompletionCheck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = SPacketQuestCompletionCheck.class, remap = false)
public interface CompletionAccess {
    @Invoker("handle")
    void vatra$handle();
}
