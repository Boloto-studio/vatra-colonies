package studio.boloto.vatracolonies.music;

/** What the server last said about this player's battle. Apart from BattleMusic, which needs Reactive Music. */
public final class BattleNews {
    static volatile BattleWatch.News now = BattleWatch.News.PEACE;

    private BattleNews() {}

    public static void received(BattleWatch.News news) {
        now = news;
    }
}
