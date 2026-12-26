package studio.boloto.vatracolonies.skills;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Skills the player's own game has to know about, because it decides how the player moves and when a bow is drawn. The
 * game sends attributes to the client by itself, so these skills are attributes and not tags. 1 is normal.
 */
public final class SkillAttributes {
    private static final DeferredRegister<Attribute> ALL = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, VatraColonies.MOD_ID);
    public static final RegistryObject<Attribute> BOW_DRAW = add("bow_draw"), CROSSBOW_LOAD = add("crossbow_load"),
            LOADING_WALK = add("loading_walk"), SNEAK_SPEED = add("sneak_speed"), FOREST_WALK = add("forest_walk");

    private SkillAttributes() {}

    private static RegistryObject<Attribute> add(String name) {
        return ALL.register(name, () -> new RangedAttribute("attribute.name.vatracolonies." + name, 1, 0, 10).setSyncable(true));
    }

    public static void register(IEventBus mod) {
        ALL.register(mod);
        mod.addListener((EntityAttributeModificationEvent event) -> ALL.getEntries().forEach(a -> event.add(EntityType.PLAYER, a.get())));
        MinecraftForge.EVENT_BUS.addListener(SkillAttributes::onUse);
    }

    /** How much better than normal, 0 without the skill. */
    public static double extra(LivingEntity entity, RegistryObject<Attribute> attribute) {
        return entity instanceof Player player && player.getAttribute(attribute.get()) != null ? player.getAttributeValue(attribute.get()) - 1 : 0;
    }

    /** Skips a tick now and then while a bow or crossbow is drawn, at the same moments on the client and the server. */
    private static void onUse(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getItem().getItem() instanceof ProjectileWeaponItem weapon)) return;
        double extra = extra(event.getEntity(), weapon instanceof CrossbowItem ? CROSSBOW_LOAD : BOW_DRAW);
        if (extra <= 0) return;
        int every = Math.max(2, (int) Math.round(1 / extra)), used = event.getItem().getUseDuration() - event.getDuration();
        if (used % every == every - 1) event.setDuration(event.getDuration() - 1);
    }
}
