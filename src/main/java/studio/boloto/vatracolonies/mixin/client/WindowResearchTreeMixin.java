package studio.boloto.vatracolonies.mixin.client;

import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.WindowResearchTree;
import com.minecolonies.core.client.gui.modules.UniversityModuleWindow;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityResearch;

/** Draws the research tree as a map in front of MineColonies' own. */
@Mixin(value = WindowResearchTree.class, remap = false)
public abstract class WindowResearchTreeMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$map(ResourceLocation branch, IBuildingView building, UniversityModuleWindow last, CallbackInfo ci) {
        CityResearch.fill((WindowResearchTree) (Object) this, branch, building, last);
    }
}
