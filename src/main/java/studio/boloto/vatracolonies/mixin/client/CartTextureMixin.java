package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Other mods' woods are called "mod:wood", and a colon can't be in a file name: the game would crash on drawing such a cart. */
@Pseudo
@Mixin(targets = {"com.jusipat.astikorcartsredux.client.renderer.entity.SupplyCartRenderer", "com.jusipat.astikorcartsredux.client.renderer.entity.HandCartRenderer",
        "com.jusipat.astikorcartsredux.client.renderer.entity.AnimalCartRenderer"}, remap = false)
public abstract class CartTextureMixin {
    @Redirect(method = "getTextureLocation", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/properties/WoodType;f_61839_()Ljava/lang/String;"), require = 0)
    private String vatra$name(WoodType wood) {
        return wood.name().replace(':', '_');
    }
}
