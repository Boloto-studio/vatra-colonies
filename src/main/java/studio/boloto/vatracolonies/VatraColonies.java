package studio.boloto.vatracolonies;

import net.minecraftforge.fml.common.Mod;

@Mod(VatraColonies.MOD_ID)
public class VatraColonies {
    public static final String MOD_ID = "vatracolonies";

    public VatraColonies() {
        Network.register();
    }
}
