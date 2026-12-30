package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.Loader;
import com.ldtteam.blockui.views.BOWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.menus.MenusConfig;

/**
 * MineColonies' windows keep their code, but read our layout when there is one: {@code minecolonies:gui/x.xml} becomes
 * {@code vatracolonies:gui/city/x.xml}; the same for the windows MineColonies Tweaks and Compatibility add. A window without one looks as MineColonies made it. The layouts come from drafts/city-menus/layouts.py.
 */
public final class CityLayouts {
    private static boolean ready;

    private CityLayouts() {}

    public static ResourceLocation swap(ResourceLocation layout) {
        String from = switch (layout.getNamespace()) {
            case "minecolonies" -> "";
            case "minecolonies_tweaks" -> "tweaks/";
            case "minecolonies_compatibility" -> "compat/";
            default -> null;
        };
        if (from == null || !layout.getPath().startsWith("gui/") || !MenusConfig.cityBook()) return layout;
        ResourceLocation ours = new ResourceLocation(VatraColonies.MOD_ID, "gui/city/" + from + layout.getPath().substring(4));
        if (Minecraft.getInstance().getResourceManager().getResource(ours).isEmpty()) return layout;
        prepare();
        return ours;
    }

    private static synchronized void prepare() {
        if (ready) return;
        ready = true;
        Loader.INSTANCE.register("vatrabook", CityBook::new);
        Loader.INSTANCE.register("vatratext", CityText::new);
        Loader.INSTANCE.register("vatrarow", CityRow::new);
        Loader.INSTANCE.register("vatrasearch", CityParts.Search::new);
        Loader.INSTANCE.register("vatrasheet", CitySheet::new);
        Loader.INSTANCE.register("vatraface", CityParts.Face::new);
        Loader.INSTANCE.register("vatrameter", CityParts.Meter::new);
        Loader.INSTANCE.register("vatracarry", CityParts.Carry::new);
        Loader.INSTANCE.register("vatrafield", CityParts.Field::new);
        Loader.INSTANCE.register("vatraresearch", CityResearch::new);
    }

    /** @return the book of a window that has our layout, else null */
    public static CityBook book(BOWindow window) {
        return window != null && !window.getChildren().isEmpty() && window.getChildren().get(0) instanceof CityBook book ? book : null;
    }

    /** @return whether a window has a layout of ours, so that what its code adds should match */
    public static boolean ours(BOWindow window) {
        return window != null && !window.getChildren().isEmpty() && (book(window) != null || window.getChildren().get(0) instanceof CitySheet || window.getChildren().get(0) instanceof CityResearch);
    }
}
