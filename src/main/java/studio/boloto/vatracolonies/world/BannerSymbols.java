package studio.boloto.vatracolonies.world;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import studio.boloto.vatracolonies.VatraColonies;

/** Vatra's own symbols for banners. Banners keep the short name (hash) in the world, so it must never change. */
public final class BannerSymbols {
    public static final List<String> NAMES = List.of("fire", "kozak_cross", "sabres", "mace", "antlers", "sun", "gear", "moon", "spruce");
    private static final DeferredRegister<BannerPattern> ALL = DeferredRegister.create(Registries.BANNER_PATTERN, VatraColonies.MOD_ID);

    static {
        for (String name : NAMES) ALL.register(name, () -> new BannerPattern("vatra_" + name));
    }

    private BannerSymbols() {}

    public static void register(IEventBus modBus) {
        ALL.register(modBus);
    }
}
