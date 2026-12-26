package com.everterra.next.ecology.marine;

import com.everterra.next.worldgen.geography.GeographyEngine;

import java.util.EnumMap;
import java.util.Locale;

public final class MarineEcologyDiagnostics {
    public static void main(String[] args) {
        var column = new MarineEcology.Column(4000, 0.6, 0.7);
        var surface = MarineEcology.sample(column, 0);
        var twilight = MarineEcology.sample(column, 500);
        var floor = MarineEcology.sample(column, 4000);
        require(surface.producers() > 0 && twilight.producers() == 0, "Primary production needs light");
        require(floor.detritivores() > 0 && floor.detritus() < twilight.detritus(), "Deep benthic detrital support");
        require(MarineEcology.sample(column, 199.99).producers() < 0.00001, "Continuous euphotic cutoff");
        require(MarineEcology.sample(new MarineEcology.Column(150, 0.6, 0.7), 30).habitat()
                == MarineEcology.Habitat.SHELF, "Shelf profile");
        for (long seed : new long[]{42, 12345, 987654321}) {
            var engine = new GeographyEngine(seed);
            var habitats = new EnumMap<MarineEcology.Habitat, Integer>(MarineEcology.Habitat.class);
            for (int z = -4; z <= 4; z++) {
                for (int x = -4; x <= 4; x++) {
                    var sample = engine.sampleTerrain(x * 200_000, z * 200_000);
                    var marine = MarineEcology.fromTerrain(sample, 0.6, 0.7);
                    require(marine.isPresent() == (sample.continentalness() < 0 && sample.elevationMeters() < 0),
                            "Marine selection must follow geography");
                    marine.ifPresent(site -> {
                        for (double fraction : new double[]{0, 0.25, 1}) {
                            double depth = site.depthMeters() * fraction;
                            var web = MarineEcology.sample(site, depth);
                            require(web.equals(MarineEcology.sample(site, depth)), "Repeated sample differs");
                            require(web.predators() <= web.forage() && web.forage() <= web.grazers() + web.detritivores(),
                                    "Trophic support increases through a transfer");
                            habitats.merge(web.habitat(), 1, Integer::sum);
                        }
                    });
                }
            }
            require(!habitats.isEmpty(), "Fixture must include ocean");
            System.out.println("seed=" + seed + " habitat samples=" + habitats);
        }
        double sum = 0;
        long start = System.nanoTime();
        for (int i = 0; i < 200_000; i++) {
            sum += MarineEcology.sample(column, i % 4001).forage();
        }
        System.out.printf(Locale.ROOT, "PASS marine diagnostics; 200000 samples in %.2f ms (checksum %.5f)%n",
                (System.nanoTime() - start) / 1e6, sum);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
