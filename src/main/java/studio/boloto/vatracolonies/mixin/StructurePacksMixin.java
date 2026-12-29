package studio.boloto.vatracolonies.mixin;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.blueprints.v1.BlueprintUtil;
import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.plans.Plans;
import studio.boloto.vatracolonies.plans.Woods;

/** Lets every building style be used in any wood, and puts our redecorated buildings in place of the originals. */
@Mixin(value = StructurePacks.class, remap = false)
public abstract class StructurePacksMixin {
    @Inject(method = "getStructurePack", at = @At("HEAD"), cancellable = true)
    private static void vatra$painted(String key, CallbackInfoReturnable<StructurePackMeta> result) {
        StructurePackMeta painted = Plans.painted(key);
        if (painted != null) result.setReturnValue(painted);
    }

    @Inject(method = "hasPack", at = @At("HEAD"), cancellable = true)
    private static void vatra$hasPainted(String key, CallbackInfoReturnable<Boolean> result) {
        Woods.Choice choice = Woods.split(key);
        if (choice != null && StructurePacks.hasPack(choice.style())) result.setReturnValue(true);
    }

    @Redirect(method = "getBlueprint(Ljava/lang/String;Ljava/nio/file/Path;Z)Lcom/ldtteam/structurize/blueprints/v1/Blueprint;",
            at = @At(value = "INVOKE", target = "Ljava/nio/file/Files;readAllBytes(Ljava/nio/file/Path;)[B"))
    private static byte[] vatra$ownPlan(Path file, String pack, Path path, boolean quiet) throws IOException {
        return Plans.read(pack, file);
    }

    @Redirect(method = "getBlueprint(Ljava/lang/String;Ljava/nio/file/Path;Z)Lcom/ldtteam/structurize/blueprints/v1/Blueprint;",
            at = @At(value = "INVOKE", target = "Lcom/ldtteam/structurize/blueprints/v1/BlueprintUtil;readBlueprintFromNBT(Lnet/minecraft/nbt/CompoundTag;)Lcom/ldtteam/structurize/blueprints/v1/Blueprint;"))
    private static Blueprint vatra$paint(CompoundTag plan, String pack, Path path, boolean quiet) {
        Plans.repaint(plan, pack, path);
        return BlueprintUtil.readBlueprintFromNBT(plan);
    }

    @Inject(method = "getBlueprints", at = @At("HEAD"), cancellable = true)
    private static void vatra$folder(String pack, String folder, CallbackInfoReturnable<List<Blueprint>> result) {
        if (!StructurePacks.waitUntilFinishedLoading()) return;
        StructurePackMeta meta = StructurePacks.getStructurePack(pack);
        if (meta == null) return;
        List<Blueprint> plans = new ArrayList<>();
        try (var files = Files.list(meta.getPath().resolve(meta.getNormalizedSubPath(folder)))) {
            for (Path file : files.toList()) {
                if (Files.isDirectory(file) || !file.toString().endsWith("blueprint")) continue;
                Blueprint plan = StructurePacks.getBlueprint(pack, file, false);
                if (plan != null) plans.add(plan);
            }
        } catch (IOException e) {
            return;
        }
        plans.sort(Comparator.comparing(Blueprint::getFileName));
        result.setReturnValue(plans);
    }

    @Inject(method = "getBlueprintData", at = @At("HEAD"), cancellable = true)
    private static void vatra$data(String pack, String path, CallbackInfoReturnable<byte[]> result) {
        if (!StructurePacks.waitUntilFinishedLoading()) return;
        StructurePackMeta meta = StructurePacks.getStructurePack(pack);
        if (meta != null) result.setReturnValue(Plans.bytes(pack, meta.getPath().resolve(meta.getNormalizedSubPath(path))));
    }
}
