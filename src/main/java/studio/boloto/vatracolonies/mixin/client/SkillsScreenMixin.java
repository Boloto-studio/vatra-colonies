package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.puffish.skillsmod.client.config.skill.ClientSkillDefinitionConfig;
import net.puffish.skillsmod.client.gui.SkillsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The skill screen's tooltip also says what a skill costs. */
@Mixin(value = SkillsScreen.class, remap = false)
public class SkillsScreenMixin {
    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/puffish/skillsmod/client/config/skill/ClientSkillDefinitionConfig;description()Lnet/minecraft/network/chat/Component;", remap = false), remap = false)
    private Component vatra$cost(ClientSkillDefinitionConfig skill) {
        Component cost = skill.cost() == 1 ? Component.translatable("vatracolonies.skill_cost.one") : Component.translatable("vatracolonies.skill_cost", skill.cost());
        return Component.empty().append(skill.description()).append("\n").append(cost.copy().withStyle(ChatFormatting.GOLD));
    }
}
