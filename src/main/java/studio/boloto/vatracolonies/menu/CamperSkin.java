package studio.boloto.vatracolonies.menu;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * What the character wears: a skin being tried on, else the one the player changed to since the game started, else the account's own, loaded
 * the way the game loads it for players in a world. The default one until that is there, or when offline.
 */
public final class CamperSkin {
    private record Worn(ResourceLocation texture, boolean slim) {}

    @Nullable
    private static Worn own, changed, tried;
    private static boolean asked;

    private CamperSkin() {}

    static void request() {
        if (asked) return;
        asked = true;
        GameProfile profile = Minecraft.getInstance().getUser().getGameProfile();
        if (profile.getId() == null) return;
        // runs in the background and answers on the game's own thread, once the picture is there; offline it never answers
        Minecraft.getInstance().getSkinManager().registerSkins(profile, (type, location, texture) -> {
            if (type == MinecraftProfileTexture.Type.SKIN) own = new Worn(location, "slim".equals(texture.getMetadata("model")));
        }, false);
    }

    /** Only on the camper, until {@link #takeOff}. The texture must be registered already. */
    static void tryOn(ResourceLocation skin, boolean slim) {
        tried = new Worn(skin, slim);
    }

    static void takeOff() {
        tried = null;
    }

    /** The player's skin really is this one now. */
    static void change(ResourceLocation skin, boolean slim) {
        changed = new Worn(skin, slim);
    }

    static ResourceLocation texture() {
        Worn worn = worn();
        return worn != null ? worn.texture : DefaultPlayerSkin.getDefaultSkin(id());
    }

    static boolean slim() {
        Worn worn = worn();
        return worn != null ? worn.slim : "slim".equals(DefaultPlayerSkin.getSkinModelName(id()));
    }

    @Nullable
    private static Worn worn() {
        return tried != null ? tried : changed != null ? changed : own;
    }

    /** For worlds joined after a change: the game would go on showing this player the old skin until a restart. @return null for everyone else */
    @Nullable
    public static ResourceLocation changedTexture(GameProfile player) {
        return isChanged(player) ? changed.texture : null;
    }

    /** @return "slim", "default" or null if this player's skin wasn't changed */
    @Nullable
    public static String changedModel(GameProfile player) {
        return isChanged(player) ? changed.slim ? "slim" : "default" : null;
    }

    private static boolean isChanged(GameProfile player) {
        return changed != null && id().equals(player.getId());
    }

    private static UUID id() {
        return UUIDUtil.getOrCreatePlayerUUID(Minecraft.getInstance().getUser().getGameProfile());
    }
}
