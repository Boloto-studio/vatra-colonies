package studio.boloto.vatracolonies.mixin.epicfight;

import java.util.Map;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import yesman.epicfight.skill.identity.RevelationSkill;

@Mixin(value = RevelationSkill.class, remap = false)
public interface RevelationSkillAccessor {
    @Accessor("maxRevelationStacks")
    Map<EntityType<?>, Integer> vatra$needed();

    @Accessor("defaultRevelationStacks")
    int vatra$usuallyNeeded();
}
