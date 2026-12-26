package studio.boloto.vatracolonies.money;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.pools.LegacySinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.AlwaysTrueTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.ProcessorRule;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts money changers' tables into new villages. Wherever a village can build a cartographer's house, it can now also build
 * the same house with a money changer's table in it, so every village style and mod is covered without any new buildings.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class VillageTables {
    /** One in this many houses is a money changer's. A village has roughly 10 to 20. */
    private static final int ONE_IN = 13;

    private VillageTables() {}

    @SubscribeEvent
    public static void onStart(ServerAboutToStartEvent event) {
        event.getServer().registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).entrySet().forEach(entry -> {
            if (entry.getKey().location().getPath().contains("village")) addTo(entry.getValue());
        });
    }

    private static void addTo(StructureTemplatePool pool) {
        List<StructurePoolElement> houses = ObfuscationReflectionHelper.getPrivateValue(StructureTemplatePool.class, pool, "f_210560_");
        List<StructurePoolElement> ours = new ArrayList<>();
        for (StructurePoolElement house : houses.stream().distinct().toList()) {
            if (!(house instanceof SinglePoolElement single)) continue;
            Either<ResourceLocation, ?> template = ObfuscationReflectionHelper.getPrivateValue(SinglePoolElement.class, single, "f_210411_");
            template.left().filter(id -> id.getPath().contains("cartographer")).ifPresent(id -> ours.add(withTable(single, id)));
        }
        if (ours.isEmpty()) return;
        int count = Math.max(1, houses.size() / (ONE_IN - 1));
        for (int i = 0; i < count; i++) houses.add(ours.get(i % ours.size()));
    }

    private static StructurePoolElement withTable(SinglePoolElement house, ResourceLocation id) {
        Holder<StructureProcessorList> before = ObfuscationReflectionHelper.getPrivateValue(SinglePoolElement.class, house, "f_210412_");
        List<StructureProcessor> steps = new ArrayList<>(before.value().list());
        steps.add(new RuleProcessor(List.of(new ProcessorRule(new BlockMatchTest(Blocks.CARTOGRAPHY_TABLE), AlwaysTrueTest.INSTANCE, MoneyChanger.table()))));
        Holder<StructureProcessorList> after = Holder.direct(new StructureProcessorList(steps));
        return (house instanceof LegacySinglePoolElement ? StructurePoolElement.legacy(id.toString(), after) : StructurePoolElement.single(id.toString(), after))
                .apply(house.getProjection());
    }
}
