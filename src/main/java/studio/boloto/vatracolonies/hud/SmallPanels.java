package studio.boloto.vatracolonies.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import studio.boloto.vatracolonies.mounts.MountKeys;
import studio.boloto.vatracolonies.party.ClientParty;
import studio.boloto.vatracolonies.party.PartyNews;

/** Under the player: the same piece in small, for a mount and the party's members. */
final class SmallPanels {
    private static final int X = 20, Y = 84, STEP = 22, HEIGHT = 20, MORE = 6, WIDTH = 92, LONGEST = 148;

    /** @param skin  a player skin for the portrait, or null to show the icon
     *  @param mana  from 0 to 1, or negative for one taller health bar */
    record Member(String id, String name, ResourceLocation skin, MountIcons.Picture icon, float health, float mana, float stamina, boolean tired) {}

    private static final Map<String, Double> SINCE = new HashMap<>();

    private SmallPanels() {}

    static List<Member> all(LocalPlayer player) {
        List<Member> all = new ArrayList<>();
        if (player.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth()) {
            all.add(new Member("mount" + mount.getId(), mount.getDisplayName().getString(), null, MountIcons.of(mount),
                    Mth.clamp(mount.getHealth() / mount.getMaxHealth(), 0, 1), -1, MountKeys.stamina(mount, Minecraft.getInstance().getFrameTime()), !MountKeys.ready(mount)));
        }
        for (PartyNews.Member member : ClientParty.state().members()) {
            PartyNews.Health health = ClientParty.health(member.id());
            PlayerInfo info = Minecraft.getInstance().getConnection() == null ? null : Minecraft.getInstance().getConnection().getPlayerInfo(member.id());
            if (member.id().equals(player.getUUID()) || !member.online() || health == null || info == null) continue;
            all.add(new Member("party" + member.id(), member.name(), info.getSkinLocation(), null, health.health(), health.mana(), -1, false));
        }
        return all;
    }

    static void draw(GuiGraphics g, List<Member> members, double now) {
        SINCE.keySet().removeIf(id -> members.stream().noneMatch(m -> m.id.equals(id)));
        HudLook look = HudLook.now();
        int down = 0;
        for (Member m : members) {
            float in = HudConfig.calm() ? 1 : (float) Math.min(1, (now - SINCE.computeIfAbsent(m.id, id -> now)) / .25);
            int x = X + look.x() - 4 - Math.round(90 * (1 - in) * (1 - in)), y = (look.plain() ? Y : 101) + down;
            down += STEP + (m.stamina >= 0 ? MORE : 0);
            g.drawManaged(() -> {
                g.setColor(1, 1, 1, in);
                piece(new Paint(g).at(x, y), m, now);
                g.setColor(1, 1, 1, 1);
            });
            if (m.skin != null) {
                RenderSystem.enableBlend();
                g.setColor(1, 1, 1, in);
                PlayerFaceRenderer.draw(g, m.skin, x + 3, y + 3, 14);
                g.setColor(1, 1, 1, 1);
            }
        }
    }

    private static void piece(Paint p, Member m, double now) {
        int width = m.skin != null ? WIDTH : Mth.clamp(Paint.width(m.name) + 40, WIDTH, LONGEST); // a mount's name fits
        IntUnaryOperator edge = y -> width - y, end = y -> width - 4 - y;
        int[] z = Paint.Z;
        boolean steed = m.stamina >= 0;
        int tall = HEIGHT + (steed ? MORE : 0);
        for (int y = 0; y < tall; y++) {
            int e = edge.applyAsInt(y);
            p.row(y, 0, e, z[0]);
            if (y == 0 || y == tall - 1) continue;
            p.row(y, 1, e - 1, y == 1 ? z[5] : y == tall - 2 ? z[2] : z[3]);
            p.row(y, 1, 2, z[5]);
            if (y == 1 || y == tall - 2) continue;
            p.row(y, 2, 18, 0x1C110C);
            p.row(y, 18, 19, z[4]);
            p.row(y, 19, 20, z[1]);
            p.row(y, 20, e - 3, y == 2 ? 0x080403 : 0x1C110C);
        }
        p.row(11, 19, edge.applyAsInt(11) - 3, z[3]);
        boolean mana = m.mana >= 0;
        int height = mana ? 4 : 6, room = end.applyAsInt(12) - 20;
        p.groove(20, 12, height, end);
        p.fill(20, 12, height, end, 0, m.health * room, mana || steed ? Paint.HEALTH : Paint.FOOD);
        if (mana) {
            int full = 20 + Math.round(m.mana * (end.applyAsInt(16) - 20));
            for (int y = 16; y < 18; y++) {
                p.row(y, 20, end.applyAsInt(y), 0x120A07);
                p.row(y, 20, Math.min(end.applyAsInt(y), full), y == 16 ? Paint.MANA[1] : Paint.MANA[3]);
            }
        }
        if (steed) { // what it has left for bursts
            p.row(18, 19, edge.applyAsInt(18) - 3, z[3]);
            int room2 = end.applyAsInt(19) - 20;
            p.groove(20, 19, 5, end);
            p.fill(20, 19, 5, end, 0, m.stamina * room2, m.tired ? Paint.TIRED : Paint.STAMINA);
        }
        if (m.health < .3F && !HudConfig.calm() && Math.sin(now * 7) > 0) p.glow(20, 12, height, end, 0xFF6A4A, .2F);
        if (m.skin == null) p.icon(m.icon.icon(), 2, steed ? 5 : 2, m.icon.colour());
        p.text(Minecraft.getInstance().font.plainSubstrByWidth(m.name, edge.applyAsInt(10) - 5 - 23), 23, 3, Paint.TEXT, 1);
    }
}
