package studio.boloto.vatracolonies;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import studio.boloto.vatracolonies.warehouse.WarehouseManager;

@Mod(VatraColonies.MOD_ID)
public class VatraColonies {
    public static final String MOD_ID = "vatracolonies";

    public VatraColonies() {
        Network.register();
        WarehouseManager.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
