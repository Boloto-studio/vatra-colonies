package studio.boloto.vatracolonies;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import studio.boloto.vatracolonies.carts.WoodCartLooks;
import studio.boloto.vatracolonies.carts.WoodCarts;
import studio.boloto.vatracolonies.fighters.FighterBodies;
import studio.boloto.vatracolonies.fighters.Raiders;
import com.mojang.serialization.Codec;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.books.BookLootModifier;
import studio.boloto.vatracolonies.books.SkillBooks;
import studio.boloto.vatracolonies.fighting.FightConfig;
import studio.boloto.vatracolonies.hints.HintConfig;
import studio.boloto.vatracolonies.jewellery.Jewellery;
import studio.boloto.vatracolonies.money.MoneyChanger;
import studio.boloto.vatracolonies.skills.HarvestModifier;
import studio.boloto.vatracolonies.skills.SkillAttributes;
import studio.boloto.vatracolonies.tavern.Shynkar;
import studio.boloto.vatracolonies.warehouse.WarehouseManager;
import studio.boloto.vatracolonies.world.BannerSymbols;
import studio.boloto.vatracolonies.flight.FlightConfig;
import studio.boloto.vatracolonies.world.WorldConfig;

@Mod(VatraColonies.MOD_ID)
public class VatraColonies {
    public static final String MOD_ID = "vatracolonies";

    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);

    public VatraColonies() {
        LinuxMemory.start();
        Network.register();
        studio.boloto.vatracolonies.plans.Hearths.register(FMLJavaModLoadingContext.get().getModEventBus());
        studio.boloto.vatracolonies.plans.Waystones.register(FMLJavaModLoadingContext.get().getModEventBus());
        studio.boloto.vatracolonies.plans.DummyStand.register(FMLJavaModLoadingContext.get().getModEventBus());
        if (ModList.get().isLoaded("create")) studio.boloto.vatracolonies.plans.Machines.register(FMLJavaModLoadingContext.get().getModEventBus());
        WarehouseManager.register(FMLJavaModLoadingContext.get().getModEventBus());
        SkillAttributes.register(FMLJavaModLoadingContext.get().getModEventBus());
        SkillBooks.register(FMLJavaModLoadingContext.get().getModEventBus());
        MoneyChanger.register(FMLJavaModLoadingContext.get().getModEventBus());
        studio.boloto.vatracolonies.body.BodyMenu.register(FMLJavaModLoadingContext.get().getModEventBus());
        BannerSymbols.register(FMLJavaModLoadingContext.get().getModEventBus());
        Jewellery.register(FMLJavaModLoadingContext.get().getModEventBus());
        LOOT.register("books", () -> BookLootModifier.CODEC);
        LOOT.register("skills", () -> HarvestModifier.CODEC);
        LOOT.register(FMLJavaModLoadingContext.get().getModEventBus());
        if (ModList.get().isLoaded("astikorcartsredux") && ModList.get().isLoaded("biomesoplenty")) {
            WoodCarts.register(FMLJavaModLoadingContext.get().getModEventBus());
            if (FMLEnvironment.dist.isClient()) WoodCartLooks.register(FMLJavaModLoadingContext.get().getModEventBus());
        }
        if (ModList.get().isLoaded("drinkbeer")) Shynkar.register(FMLJavaModLoadingContext.get().getModEventBus());
        if (ModList.get().isLoaded("epicfight")) {
            Raiders.register(FMLJavaModLoadingContext.get().getModEventBus());
            if (FMLEnvironment.dist.isClient()) FighterBodies.register(FMLJavaModLoadingContext.get().getModEventBus());
        }
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, HintConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, FightConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, WorldConfig.SPEC);
        if (FMLEnvironment.dist.isClient() && studio.boloto.vatracolonies.deck.DeckHere.YES) studio.boloto.vatracolonies.deck.Deck.start();
        if (ModList.get().isLoaded("iceandfire")) {
            ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, FlightConfig.SPEC, "vatracolonies-flight.toml");
            ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, FlightConfig.VIEW, "vatracolonies-flight-view.toml");
        }
    }
}
