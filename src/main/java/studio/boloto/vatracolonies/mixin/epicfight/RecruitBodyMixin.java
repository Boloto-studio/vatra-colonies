package studio.boloto.vatracolonies.mixin.epicfight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.fighters.FighterBodies;

import java.util.Map;

/** The recruits' fight data asks for a villager's body, but Vatra's recruits wear player skins: that tore the skin into flaps. */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.RenderEngine", remap = false)
public class RecruitBodyMixin {
    @Shadow private Map entityRendererCache;

    @SuppressWarnings("unchecked")
    @Inject(method = "registerCustomEntityRenderer", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void vatra$human(EntityType<?> type, String body, CompoundTag data, CallbackInfo info) {
        var id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (id == null || !id.getNamespace().equals("recruits") || !"zombie_villager".equals(body)) return;
        entityRendererCache.put(type, FighterBodies.human(type));
        info.cancel();
    }
}
