package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.platform.Lighting;
import com.talhanation.recruits.FactionEvents;
import com.talhanation.recruits.Main;
import com.talhanation.recruits.client.ClientManager;
import com.talhanation.recruits.network.MessageAddPlayerToTeam;
import com.talhanation.recruits.network.MessageChangeDiplomacyStatus;
import com.talhanation.recruits.network.MessageLeaveTeam;
import com.talhanation.recruits.network.MessageRemoveFromTeam;
import com.talhanation.recruits.network.MessageSaveTeamSettings;
import com.talhanation.recruits.network.MessageSendJoinRequestTeam;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsDiplomacyManager.DiplomacyStatus;
import com.talhanation.recruits.world.RecruitsFaction;
import com.talhanation.recruits.world.RecruitsPlayerInfo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.scores.PlayerTeam;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.menus.AllianceBook.Alliance;
import studio.boloto.vatracolonies.menus.AllianceBook.Flag;
import studio.boloto.vatracolonies.menus.AllianceBook.Member;
import studio.boloto.vatracolonies.menus.AllianceBook.Mood;
import studio.boloto.vatracolonies.menus.AllianceBook.Own;

/** The players' alliances, which Recruits calls factions or teams. Only loaded when that mod is there. */
final class Alliances {
    /** Asked while the leader was away: the server keeps that, but Recruits fails before it tells the players. */
    private static final java.util.Set<String> ASKED = new java.util.HashSet<>();

    private Alliances() {}

    @SuppressWarnings("unchecked")
    static List<Alliance> all() {
        List<Alliance> all = new ArrayList<>();
        if (ClientManager.factions != null) for (RecruitsFaction each : (List<RecruitsFaction>) ClientManager.factions) all.add(alliance(each));
        all.sort(Comparator.comparing((Alliance a) -> !a.own()).thenComparing(Alliance::name, String.CASE_INSENSITIVE_ORDER));
        return all;
    }

    private static Alliance alliance(RecruitsFaction each) {
        RecruitsFaction mine = ClientManager.ownFaction;
        boolean own = mine != null && mine.getStringID().equals(each.getStringID());
        DiplomacyStatus status = mine == null || own ? DiplomacyStatus.NEUTRAL : ClientManager.getRelation(mine.getStringID(), each.getStringID());
        String name = each.getTeamDisplayName() == null || each.getTeamDisplayName().isBlank() ? each.getStringID() : each.getTeamDisplayName();
        return new Alliance(each.getStringID(), name, each.getTeamLeaderName(), flag(each.getBanner()), each.getPlayers(), each.getMaxPlayers(),
                status == DiplomacyStatus.ALLY ? Mood.FRIENDS : status == DiplomacyStatus.ENEMY ? Mood.ENEMIES : Mood.NEUTRAL, own,
                ASKED.contains(each.getStringID()) || each.getJoinRequests().contains(Minecraft.getInstance().getUser().getName()));
    }

    @Nullable
    @SuppressWarnings("unchecked")
    static Own own(Player player) {
        RecruitsFaction mine = ClientManager.ownFaction;
        if (mine == null) return null;
        ASKED.clear();
        int land = 0;
        for (RecruitsClaim claim : (List<RecruitsClaim>) ClientManager.recruitsClaims)
            if (claim.getOwnerFaction() != null && mine.getStringID().equals(claim.getOwnerFaction().getStringID())) land += claim.getClaimedChunks().size();
        boolean leads = player.getUUID().equals(mine.getTeamLeaderUUID());
        List<String> requests = new ArrayList<>(mine.getJoinRequests());
        return new Own(alliance(mine), leads, ClientManager.isFactionEditingAllowed, land, mine.getNPCs(), members(mine, player), requests);
    }

    private static List<Member> members(RecruitsFaction mine, Player player) {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        PlayerTeam team = player.level().getScoreboard().getPlayerTeam(mine.getStringID());
        if (team != null) for (String name : team.getPlayers()) if (name.matches("\\w{1,16}")) names.add(name); // soldiers are in there with long ids
        names.add(mine.getTeamLeaderName());
        List<Member> all = new ArrayList<>();
        for (String name : names) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(name);
            all.add(new Member(name, info == null ? null : info.getSkinLocation(), name.equals(mine.getTeamLeaderName()), info != null, name.equals(player.getGameProfile().getName())));
        }
        all.sort(Comparator.comparing(member -> !member.leader()));
        return all;
    }

    private static Flag flag(@Nullable CompoundTag banner) {
        ItemStack stack = banner == null ? ItemStack.EMPTY : ItemStack.of(banner);
        if (!(stack.getItem() instanceof BannerItem item)) return (g, x, y, w, h) -> g.fill(x, y, x + w, y + h, 0xFFAD8854);
        var patterns = BannerBlockEntity.createPatterns(item.getColor(), BannerBlockEntity.getItemPatterns(stack));
        return (g, x, y, w, h) -> {
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Art.DARK);
            g.flush();
            ModelPart flag = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.BANNER).getChild("flag");
            Lighting.setupForFlatItems();
            g.pose().pushPose();
            g.pose().translate(x, y, 0); // the cloth is 20 by 40 at this size, as in the loom
            g.pose().scale(w / 20f, h / 40f, 1);
            g.pose().translate(-2, 44, 0);
            g.pose().scale(24, -24, 1);
            g.pose().translate(.5f, .5f, .5f);
            g.pose().scale(2 / 3f, -2 / 3f, -2 / 3f);
            flag.xRot = 0;
            flag.y = -32;
            BannerRenderer.renderPatterns(g.pose(), g.bufferSource(), 0xF000F0, OverlayTexture.NO_OVERLAY, flag, ModelBakery.BANNER_BASE, true, patterns);
            g.pose().popPose();
            g.flush();
            Lighting.setupFor3DItems();
        };
    }

    // ---- what can be done; the server answers with new lists

    /** Recruits' own window to start an alliance or change its name and banner: it has slots for the banner and the coins. */
    static void edit(Player player) {
        FactionEvents.openTeamEditScreen(player);
    }

    static void ask(Player player, String id) {
        ASKED.add(id);
        Main.SIMPLE_CHANNEL.sendToServer(new MessageSendJoinRequestTeam(player.getUUID(), id));
    }

    static void accept(String name) {
        RecruitsFaction mine = ClientManager.ownFaction;
        if (mine == null || !mine.canAddPlayer()) return;
        mine.removeJoinRequest(name);
        Main.SIMPLE_CHANNEL.sendToServer(new MessageAddPlayerToTeam(mine.getStringID(), name));
    }

    static void remove(String name) {
        Main.SIMPLE_CHANNEL.sendToServer(new MessageRemoveFromTeam(name));
    }

    /** @param next who leads from now on, if the player did until now */
    static void leave(@Nullable String next) {
        RecruitsFaction mine = ClientManager.ownFaction;
        if (mine == null) return;
        if (next != null) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(next);
            if (info == null) return; // gone in the meantime
            mine.setTeamLeaderID(info.getProfile().getId());
            mine.setTeamLeaderName(next);
            Main.SIMPLE_CHANNEL.sendToServer(new MessageSaveTeamSettings(mine, 0));
        }
        Main.SIMPLE_CHANNEL.sendToServer(new MessageLeaveTeam());
        ClientManager.ownFaction = null;
    }

    @SuppressWarnings("unchecked")
    static void relation(String other, Mood mood) {
        RecruitsFaction mine = ClientManager.ownFaction;
        if (mine == null) return;
        for (RecruitsFaction each : (List<RecruitsFaction>) ClientManager.factions) {
            if (each.getStringID().equals(other)) Main.SIMPLE_CHANNEL.sendToServer(new MessageChangeDiplomacyStatus(mine, each,
                    mood == Mood.FRIENDS ? DiplomacyStatus.ALLY : mood == Mood.ENEMIES ? DiplomacyStatus.ENEMY : DiplomacyStatus.NEUTRAL));
        }
    }
}
