package com.everterra.next.ecology.marine;

public final class MarineSuccessionDiagnostics {
    public static void main(String[] args) {
        require(MarineSuccession.canColonize(0.8, 2, 0.3), "Lit substrate near existing cover");
        require(!MarineSuccession.canColonize(0.2, 4, 0), "Dark water");
        require(!MarineSuccession.canColonize(0.8, 0, 0), "No propagule source");
        require(MarineSuccession.inherit(7, 22, 10, 0) == 7, "Low-salinity selection");
        require(MarineSuccession.inherit(7, 22, 21, 1) == 23, "High-salinity selection with variation");
        require(MarineSuccession.inherit(5, 20, 8, -1) == 5, "Trait remains within model bounds");
        System.out.println("PASS seagrass succession and heritable salinity preference");
    }

    private static void require(boolean passed, String description) {
        if (!passed) throw new IllegalStateException(description);
    }
}
