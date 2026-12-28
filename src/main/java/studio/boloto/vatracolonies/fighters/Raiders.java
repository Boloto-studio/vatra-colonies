package studio.boloto.vatracolonies.fighters;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import yesman.epicfight.api.forgeevent.EntityPatchRegistryEvent;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.entity.ai.attribute.EpicFightAttributes;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * MineColonies' raiders fight with Epic Fight's moves. Only those with a plain human body: mummies, amazons and norsemen
 * have bodies of their own that its moves would tear apart. Loaded only when Epic Fight is installed.
 */
public final class Raiders {
    private static final List<String> NAMES = Stream.of("barbarian", "archerbarbarian", "chiefbarbarian", "pirate", "archerpirate", "chiefpirate",
            "drownedpirate", "drownedarcherpirate", "drownedchiefpirate").flatMap(name -> Stream.of(name, "camp" + name)).toList();

    private Raiders() {}

    public static void register(IEventBus modBus) {
        if (!ModList.get().isLoaded("minecolonies")) return;
        modBus.addListener((EntityPatchRegistryEvent event) -> types().forEach(type -> event.getTypeEntry().put(type, entity -> RaiderPatch::new)));
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> types().forEach(type -> Armatures.registerEntityTypeArmature(type, patch -> Armatures.BIPED))));
        modBus.addListener(Raiders::attributes);
    }

    static Stream<EntityType<?>> types() {
        return NAMES.stream().map(name -> new ResourceLocation("minecolonies", name)).filter(ForgeRegistries.ENTITY_TYPES::containsKey)
                .<EntityType<?>>map(ForgeRegistries.ENTITY_TYPES::getValue).filter(Objects::nonNull);
    }

    @SuppressWarnings("unchecked")
    private static void attributes(EntityAttributeModificationEvent event) {
        List<RegistryObject<Attribute>> needed = List.of(EpicFightAttributes.WEIGHT, EpicFightAttributes.ARMOR_NEGATION, EpicFightAttributes.IMPACT,
                EpicFightAttributes.MAX_STRIKES, EpicFightAttributes.STUN_ARMOR, EpicFightAttributes.OFFHAND_ATTACK_SPEED, EpicFightAttributes.OFFHAND_MAX_STRIKES,
                EpicFightAttributes.OFFHAND_ARMOR_NEGATION, EpicFightAttributes.OFFHAND_IMPACT);
        types().forEach(type -> needed.forEach(attribute -> {
            EntityType<? extends LivingEntity> raider = (EntityType<? extends LivingEntity>) type;
            if (!event.has(raider, attribute.get())) event.add(raider, attribute.get());
        }));
        // every hit of a move asks for this one, and a creature without it crashes the game
        types().forEach(type -> {
            EntityType<? extends LivingEntity> raider = (EntityType<? extends LivingEntity>) type;
            if (!event.has(raider, Attributes.ATTACK_KNOCKBACK)) event.add(raider, Attributes.ATTACK_KNOCKBACK);
        });
    }
}
