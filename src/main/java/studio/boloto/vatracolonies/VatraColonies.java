package studio.boloto.vatracolonies;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import studio.boloto.vatracolonies.hints.HintConfig;
import studio.boloto.vatracolonies.warehouse.WarehouseManager;

@Mod(VatraColonies.MOD_ID)
public class VatraColonies {
    public static final String MOD_ID = "vatracolonies";

    public VatraColonies() {
        LinuxMemory.start();
        Network.register();
        WarehouseManager.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, HintConfig.SPEC);
    }
}
