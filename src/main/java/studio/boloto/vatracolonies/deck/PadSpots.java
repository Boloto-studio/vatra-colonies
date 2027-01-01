package studio.boloto.vatracolonies.deck;

/** For windows and parts of them that draw their own buttons: says where those are, so that the Deck's stick can walk over them. */
public interface PadSpots {
    interface Out {
        /** In the window's own units, the same its clicks arrive in. */
        void add(float x, float y, float w, float h);
    }

    void padSpots(Out out);

    /**
     * The bumpers.
     *
     * @return whether it turned a page
     */
    default boolean padTurn(int by) {
        return false;
    }

    /**
     * X, for the one thing a window is there for when it is far from the rest.
     *
     * @return the button the stick should go to next, or null if there is nothing to do
     */
    @org.jetbrains.annotations.Nullable
    default Object padExtra() {
        return null;
    }

    /** Called before the stick goes to a place, in case it is out of sight. @return how far everything moved, {x, y} */
    default float[] padShow(float x, float y, float w, float h) {
        return new float[2];
    }
}
