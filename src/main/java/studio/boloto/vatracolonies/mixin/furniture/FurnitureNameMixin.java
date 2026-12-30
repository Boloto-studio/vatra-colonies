package studio.boloto.vatracolonies.mixin.furniture;

import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Valhelsia Furniture gives a chair with a hay seat, one with a red seat and a plain one the same name. MineColonies' builders keep their list of materials
 * by name, so they counted different chairs as one: the list said everything was there while the builder still waited for the other kind.
 */
@Pseudo
@Mixin(targets = {"net.valhelsia.valhelsia_furniture.common.block.ChairBlock", "net.valhelsia.valhelsia_furniture.common.block.UpholsteredChairBlock",
        "net.valhelsia.valhelsia_furniture.common.block.TableclothTableBlock", "net.valhelsia.valhelsia_furniture.common.block.StoolBlock"}, remap = false)
public class FurnitureNameMixin {
    // getDescriptionId(), by its name in the finished game
    @Inject(method = "m_7705_", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void vatra$ownName(CallbackInfoReturnable<String> cir) {
        var id = ForgeRegistries.BLOCKS.getKey((Block) (Object) this);
        if (id != null) cir.setReturnValue("block." + id.getNamespace() + "." + id.getPath());
    }
}
