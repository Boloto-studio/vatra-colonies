package studio.boloto.vatracolonies.money;

/** What a number of emeralds is in coins: 10 copper = 1 silver = 1 emerald, 10 silver = 1 gold. */
record Price(String coin, int count) {
    static final String COPPER = "kubejs:copper_coin", SILVER = "kubejs:silver_coin", GOLD = "kubejs:gold_coin";
    static final int STEP = 10;         // copper in a silver coin, silver in a gold coin
    static final int VILLAGER_ASKS = 15, VILLAGER_GIVES = 7; // copper for a silver coin at a villager who isn't a money changer
    static final int GOLD_FROM = 33;    // emeralds; 65 would keep gold out of nearly all trades
    static final int SILVER_XP = 20;    // villagers give 20 or more experience for selling to them from level 3

    /** What a player pays. Gold is rounded up, so it never makes anything cheaper. */
    static Price asked(int emeralds) {
        if (emeralds == 1) return new Price(COPPER, STEP);
        if (emeralds < GOLD_FROM) return new Price(SILVER, emeralds);
        return new Price(GOLD, Math.min(64, (emeralds + STEP - 1) / STEP));
    }

    /** What a player gets: never gold. One emerald is 10 copper from new villagers and 1 silver from experienced ones. */
    static Price paid(int emeralds, int xp) {
        if (emeralds == 1 && xp < SILVER_XP) return new Price(COPPER, STEP);
        return new Price(SILVER, emeralds);
    }
}
