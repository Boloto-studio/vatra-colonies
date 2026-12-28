package studio.boloto.vatracolonies.fighters;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.forgeevent.ModelBuildEvent;
import yesman.epicfight.api.model.JsonModelLoader;
import yesman.epicfight.client.mesh.HumanoidMesh;
import yesman.epicfight.client.renderer.patched.entity.PatchedEntityRenderer;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;


import java.util.List;

/** The raiders' skins are the oldest kind, 64x32. Epic Fight's body for old skins expects 64x64, so its picture coordinates are stretched. */
public final class FighterBodies {
    private static HumanoidMesh raider;

    private FighterBodies() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void register(IEventBus modBus) {
        modBus.addListener((ModelBuildEvent.MeshBuild event) -> {
            raider = null;
            ResourceLocation file = new ResourceLocation("epicfight", "animmodels/entity/biped_old_texture.json");
            try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
                JsonObject body = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray places = body.getAsJsonObject("vertices").getAsJsonObject("uvs").getAsJsonArray("array");
                for (int i = 1; i < places.size(); i += 2) places.set(i, new JsonPrimitive(places.get(i).getAsFloat() * 2));
                raider = new JsonModelLoader(body, file).loadAnimatedMesh(HumanoidMesh::new);
                Meshes.addMesh(new ResourceLocation("vatracolonies", "entity/raider"), raider); // so Epic Fight frees it on the next reload
            } catch (Exception problem) {
                LogUtils.getLogger().warn("Raiders keep Epic Fight's plain old body, their faces will look wrong", problem);
            }
        });
        modBus.addListener((PatchedRenderersEvent.Add event) -> {
            EntityRendererProvider.Context context = event.getContext();
            Raiders.types().forEach(type -> event.addPatchedEntityRenderer(type, t -> new PHumanoidRenderer(() -> raider == null ? Meshes.BIPED_OLD_TEX : raider, context, t).initLayerLast(context, t)));
        });
    }

    /** A body for today's 64x64 player skins, with whatever clothes the creature's own renderer adds. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static PatchedEntityRenderer human(EntityType<?> type) {
        Minecraft game = Minecraft.getInstance();
        var dispatcher = game.getEntityRenderDispatcher();
        var context = new EntityRendererProvider.Context(dispatcher, game.getItemRenderer(), game.getBlockRenderer(), dispatcher.getItemInHandRenderer(),
                game.getResourceManager(), game.getEntityModels(), game.font);
        PHumanoidRenderer body = new PHumanoidRenderer(() -> Meshes.BIPED, context, type);
        for (String layer : List.of("BiomeLayer", "TeamColorLayer", "CompanionLayer")) {
            try {
                body.addPatchedLayer(Class.forName("com.talhanation.recruits.client.render.layer.RecruitHuman" + layer), new ClothesLayer());
            } catch (ClassNotFoundException renamed) {
                LogUtils.getLogger().warn("Recruits has no {} any more, so that part of their clothes won't move with them", layer);
            }
        }
        return body.initLayerLast(context, type);
    }
}
