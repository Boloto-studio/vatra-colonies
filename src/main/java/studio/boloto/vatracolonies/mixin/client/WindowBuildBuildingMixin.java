package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.WindowBuildBuilding;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Tuple;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import studio.boloto.vatracolonies.citybook.CityLayouts;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CitySheet;

/** Shows which building is upgraded, and to what level. */
@Mixin(value = WindowBuildBuilding.class, remap = false)
public abstract class WindowBuildBuildingMixin {
    @Shadow @Final private List<Tuple<String, BlockPos>> builders;

    /** The first choice is no builder in particular, which MineColonies calls "Builder:". */
    @Inject(method = "updateBuilders", at = @At(value = "INVOKE", target = "Lcom/minecolonies/core/client/gui/WindowBuildBuilding;initBuilderNavigation()V"))
    private void vatra$anyone(CallbackInfo ci) {
        if (CityLayouts.ours((BOWindow) (Object) this)) builders.set(0, new Tuple<>(I18n.get("gui.vatracolonies.citybook.anybuilder"), builders.get(0).getB()));
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$which(IColonyView colony, IBuildingView building, CallbackInfo ci) {
        if (((BOWindow) (Object) this).getChildren().get(0) instanceof CitySheet sheet) sheet.about(building);
    }
}
