package studio.boloto.vatracolonies.carts;

import com.jusipat.astikorcartsredux.client.renderer.texture.AssembledTexture;
import com.jusipat.astikorcartsredux.client.renderer.texture.AssembledTextureFactory;
import com.jusipat.astikorcartsredux.client.renderer.texture.Material;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Puts the carts' looks together from planks and logs, laid out as AstikorCarts Redux does it for its own woods. */
public final class WoodCartLooks {
    private WoodCartLooks() {}

    public static void register(IEventBus bus) {
        bus.addListener(WoodCartLooks::make);
    }

    private static void make(TextureStitchEvent.Post event) {
        if (!event.getAtlas().location().equals(TextureAtlas.LOCATION_BLOCKS)) return;
        AssembledTextureFactory all = new AssembledTextureFactory();
        for (String wood : WoodCarts.WOODS) {
            all.add(cart(wood, "animal_cart").add(planks(wood).fill(0, 0, 60, 38, Material.R0, 0, 2).fill(0, 28, 20, 33, Material.R90, 4, -2).fill(12, 30, 8, 31, Material.R270, 0, 4))
                    .add(stripped(wood)).add(log(wood).fill(0, 21, 60, 4, Material.R90).fill(46, 60, 8, 4, Material.R90)).add(stone()));
            all.add(load(cart(wood, "supply_cart").add(planks(wood).fill(0, 0, 60, 45, Material.R0, 0, 2).fill(0, 27, 60, 8, Material.R0, 0, 1))
                    .add(stripped(wood)).add(log(wood).fill(0, 23, 54, 4, Material.R90).fill(46, 60, 8, 4, Material.R90))));
            all.add(load(cart(wood, "hand_cart").add(planks(wood).fill(0, 0, 52, 43, Material.R0, 0, 2).fill(0, 24, 42, 4, Material.R0, 0, 1))
                    .add(stripped(wood)).add(log(wood).fill(0, 20, 46, 4, Material.R90).fill(46, 60, 8, 4, Material.R90))));
        }
        all.bake();
    }

    /** The name CartTextureMixin makes of a wood with a mod's name in it. */
    private static AssembledTexture cart(String wood, String kind) {
        return new AssembledTexture(new ResourceLocation("astikorcartsredux", "textures/entity/" + WoodCarts.FROM + "_" + wood + "_" + kind + ".png"), 64, 64);
    }

    private static Material of(String block) {
        return new Material(new ResourceLocation(block), 16);
    }

    private static Material planks(String wood) {
        return of(WoodCarts.FROM + ":block/" + wood + "_planks");
    }

    private static Material log(String wood) {
        return of(WoodCarts.FROM + ":block/" + wood + "_log");
    }

    private static Material stripped(String wood) {
        return of(WoodCarts.FROM + ":block/stripped_" + wood + "_log").fill(54, 54, 10, 10, Material.R0, 0, 2);
    }

    private static Material stone() {
        return of("block/stone").fill(62, 55, 2, 9);
    }

    /** What lies on the cart: a basket and earth for flowers. */
    private static AssembledTexture load(AssembledTexture cart) {
        return cart.add(stone())
                .add(of("block/composter_side").fill(16, 47, 44, 5, Material.R0, -2, 1).fill(16, 54, 38, 5, Material.R0, -2, -6))
                .add(of("block/composter_top").fill(18, 45, 10, 2, Material.R0, -2, 3).fill(28, 45, 10, 2, Material.R0, 10, 3).fill(18, 52, 8, 2, Material.R0, 0, -4).fill(26, 52, 9, 2, Material.R0, 11, -4))
                .add(of("block/dirt").fill(0, 45, 16, 17));
    }
}
