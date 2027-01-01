package studio.boloto.vatracolonies.deck;

/** Something in a window that can be pressed. In the interface's units, {@code of} says what it is. */
record Target(Object of, double x, double y, double w, double h) {
    double midX() {
        return x + w / 2;
    }

    double midY() {
        return y + h / 2;
    }

    boolean has(double px, double py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    /** How far away another one is in a direction, or infinity if it isn't there at all. */
    double to(Target other, int dx, int dy) {
        double ahead = dx != 0 ? (other.midX() - midX()) * dx : (other.midY() - midY()) * dy;
        if (ahead < 1) return Double.POSITIVE_INFINITY;
        double gap = dx > 0 ? other.x - x - w : dx < 0 ? x - other.x - other.w : dy > 0 ? other.y - y - h : y - other.y - other.h;
        if (gap < -Math.min(dx != 0 ? w : h, dx != 0 ? other.w : other.h) / 2) return Double.POSITIVE_INFINITY;
        double aside = dx != 0 ? Math.max(0, Math.max(other.y - y - h, y - other.y - other.h)) : Math.max(0, Math.max(other.x - x - w, x - other.x - other.w));
        double off = Math.abs(dx != 0 ? other.midY() - midY() : other.midX() - midX());
        return Math.max(0, gap) + aside * 3 + off * .25;
    }
}
