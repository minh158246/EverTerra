package com.everterra.next.worldgen.geography.water;

/** A simplified freshwater temperature and dissolved-oxygen profile. */
public final class LakeLayers {
    public static final int YEAR_TICKS = 48 * 24_000;

    private LakeLayers() {}

    public static double season(long gameTime, int z) {
        double latitudePhase = z >= 0 ? 0 : Math.PI;
        return Math.cos(Math.floorMod(gameTime, YEAR_TICKS) * Math.TAU / YEAR_TICKS + latitudePhase);
    }

    public static Column column(double biomeTemperature, double season, double wind, double organicLoad,
                                int depth, boolean ice) {
        double mean = Math.clamp(10 + 12 * biomeTemperature, 3, 30);
        double surface = ice ? 0.7 : Math.clamp(mean + 10 * season, 0.7, 33);
        double deep = ice ? 4 : Math.clamp(4 + (mean - 4) * 0.27, 4, 14);
        double contrast = Math.abs(surface - deep);
        double mixing = ice ? 1 : 2.5 + 9 * Math.clamp(wind, 0, 1) + Math.max(0, 8 - contrast) * 0.7;
        boolean turnover = !ice && (depth <= 5 || mixing >= depth || contrast < 2.7);
        double organic = Math.clamp(organicLoad, 0, 1);
        if (turnover) {
            double temperature = surface * 0.62 + deep * 0.38;
            double oxygen = saturation(temperature) - 0.55 * organic;
            return new Column(temperature, temperature, oxygen, oxygen, depth, depth, Regime.MIXED);
        }
        double topOxygen = saturation(surface) - (ice ? 0.9 : 0);
        double deficit = (ice ? 1.9 : 1.3) + organic * (2.2 + Math.min(3.8, depth * 0.20))
                + Math.min(1.3, contrast * 0.069);
        return new Column(surface, deep, topOxygen, Math.max(1.2, topOxygen - deficit),
                depth, Math.min(depth - 1, mixing), ice ? Regime.ICE_COVERED : Regime.STRATIFIED);
    }

    private static double saturation(double temperature) {
        return Math.clamp(12.2 - 0.22 * temperature, 5.5, 12);
    }

    public enum Regime { MIXED, STRATIFIED, ICE_COVERED }

    public record Column(double surfaceTemperature, double bottomTemperature, double surfaceOxygen,
                         double bottomOxygen, int depth, double mixedDepth, Regime regime) {
        public Sample at(double blocksBelowSurface) {
            double contrast = Math.clamp((blocksBelowSurface - mixedDepth) / Math.max(1, depth - 1 - mixedDepth), 0, 1);
            contrast = contrast * contrast * (3 - 2 * contrast);
            return new Sample(surfaceTemperature + (bottomTemperature - surfaceTemperature) * contrast,
                    surfaceOxygen + (bottomOxygen - surfaceOxygen) * contrast);
        }
    }

    public record Sample(double temperatureCelsius, double oxygenMgPerL) {}
}
