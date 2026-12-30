package studio.boloto.vatracolonies.fighting;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPAddLearnedSkill;
import yesman.epicfight.network.server.SPChangeSkill;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillCategories;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Everybody can dodge from the start: a player who knows no dodge gets Epic Fight's roll. Blocking is still learned from a skill book. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class FirstMoves {
    private FirstMoves() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ModList.get().isLoaded("epicfight")) Roll.teach(player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ModList.get().isLoaded("epicfight")) Roll.teach(player);
    }

    private static final class Roll {
        static void teach(ServerPlayer player) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            if (patch == null || patch.getSkillCapability().hasCategory(SkillCategories.DODGE) || patch.getSkill(SkillSlots.DODGE).getSkill() != null) return;
            Skill roll = yesman.epicfight.api.data.reloader.SkillManager.getSkill("epicfight:roll");
            if (roll == null || !patch.getSkill(SkillSlots.DODGE).setSkill(roll)) return;
            patch.getSkillCapability().addLearnedSkill(roll);
            EpicFightNetworkManager.sendToPlayer(new SPChangeSkill(SkillSlots.DODGE, roll.toString(), SPChangeSkill.State.ENABLE), player);
            EpicFightNetworkManager.sendToPlayer(new SPAddLearnedSkill(roll.toString()), player);
        }
    }
}
