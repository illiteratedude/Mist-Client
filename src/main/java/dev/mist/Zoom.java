package dev.mist;

public final class Zoom {
    private static long last;
    private static double amount;

    public static double amount() {
        long now = System.nanoTime();
        double seconds = Math.clamp((now - last) * 1e-9, 0, .08);
        last = now;
        if (!Mist.SETTINGS.enabled(Settings.Option.ZOOM) || !Mist.privateWorld()) return amount = 0;
        double goal = Mist.zoomHeld() ? 1 : 0;
        amount += (goal - amount) * -Math.expm1(-seconds * 18);
        if (Math.abs(goal - amount) < .001) amount = goal;
        return amount;
    }

    public static double handFov() {
        return Mist.suspended ? 70 : Mist.SETTINGS.handFov + 18 * amount();
    }

    public static double magnification() {
        return 1 + (Mist.SETTINGS.zoomPower - 1) * amount();
    }
}
