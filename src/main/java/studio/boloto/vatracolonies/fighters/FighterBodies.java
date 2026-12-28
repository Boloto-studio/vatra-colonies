package studio.boloto.vatracolonies.fighters;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.client.renderer.patched.entity.PatchedEntityRenderer;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;

/** The raiders' skins are the old 64x32 kind, like a zombie's. */
public final class FighterBodies {
    private FighterBodies() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void register(IEventBus modBus) {
        modBus.addListener((PatchedRenderersEvent.Add event) -> {
            EntityRendererProvider.Context context = event.getContext();
            Raiders.types().forEach(type -> event.addPatchedEntityRenderer(type, t -> new PHumanoidRenderer(() -> Meshes.BIPED_OLD_TEX, context, t).initLayerLast(context, t)));
        });
    }

    /** A body for today's 64x64 player skins, with whatever clothes the creature's own renderer adds. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static PatchedEntityRenderer human(EntityType<?> type) {
        Minecraft game = Minecraft.getInstance();
        var dispatcher = game.getEntityRenderDispatcher();
        var context = new EntityRendererProvider.Context(dispatcher, game.getItemRenderer(), game.getBlockRenderer(), dispatcher.getItemInHandRenderer(),
                game.getResourceManager(), game.getEntityModels(), game.font);
        return new PHumanoidRenderer(() -> Meshes.BIPED, context, type).initLayerLast(context, type);
    }
}
