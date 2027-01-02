package studio.boloto.vatracolonies.flight;

/** Every mount that can fly with a rider carries this, see mixin/flight. */
public interface FlyingBody {
    Flight vatra$flight();

    /** The model and what the last ticks looked like. Never saved: a flight starts fresh. */
    final class Flight {
        public final FlightModel model = new FlightModel();
        /** The rider's own game is flying it with the model right now. */
        public boolean flying;
        /** Its rider, in this game, holds it back. */
        public boolean braking;
        boolean wasAirborne, known;
        double lastX, lastZ, flatSpeed; // blocks per tick, for the server
        int nothingBelow; // ticks, for the server
        float lastYaw;
        public float roll, rollO;
        /** How the body moves, only on the client. */
        public final Motion motion = new Motion();
    }
}
