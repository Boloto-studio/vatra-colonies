package studio.boloto.vatracolonies.menu;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;

/** The player's own skin, loaded the way the game loads it for players in a world. The default one until then, or when offline. */
final class CamperSkin {
    private static ResourceLocation own;
    private static boolean ownSlim, asked;

    private CamperSkin() {}

    static void request() {
        if (asked) return;
        asked = true;
        GameProfile profile = Minecraft.getInstance().getUser().getGameProfile();
        if (profile.getId() == null) return;
        // runs in the background and answers on the game's own thread, once the picture is there; offline it never answers
        Minecraft.getInstance().getSkinManager().registerSkins(profile, (type, location, texture) -> {
            if (type == MinecraftProfileTexture.Type.SKIN) set(location, "slim".equals(texture.getMetadata("model")));
        }, false);
    }

    /** @return true if the character wore another skin of the player's before */
    static boolean set(ResourceLocation skin, boolean slim) {
        boolean changed = own != null && !own.equals(skin);
        own = skin;
        ownSlim = slim;
        return changed;
    }

    static ResourceLocation texture() {
        return own != null ? own : DefaultPlayerSkin.getDefaultSkin(id());
    }

    static boolean slim() {
        return own != null ? ownSlim : "slim".equals(DefaultPlayerSkin.getSkinModelName(id()));
    }

    private static UUID id() {
        return UUIDUtil.getOrCreatePlayerUUID(Minecraft.getInstance().getUser().getGameProfile());
    }
}
