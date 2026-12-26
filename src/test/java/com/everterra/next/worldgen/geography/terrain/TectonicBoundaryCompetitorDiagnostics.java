package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Read-only diagnostic for second/third-nearest plate competition.
 * It does not modify production world-generation code.
 */
public final class TectonicBoundaryCompetitorDiagnostics {
    static final double SCALE = 5_580_000.0;
    static final double WIDTH = SCALE * 0.055;
    static final int RADIUS = 4_000;
    static final int STEP = 250;
    static final int SIDE = RADIUS * 2 / STEP + 1;

    static final Spot[] SPOTS = {
        new Spot(314159265L, -4_010_000, 10_842_000, "motion-switch-250m")
    };

    private TectonicBoundaryCompetitorDiagnostics() {}

    public static void main(String[] args) throws Exception {
        Access api = new Access();
        System.out.printf(
            "COMPETITOR GRID: radius=%d step=%d grid=%dx%d; comparing nearest plate against 2nd and 3rd%n",
            RADIUS, STEP, SIDE, SIDE
        );
        for (Spot spot : SPOTS) run(spot, api);
    }

    static void run(Spot spot, Access api) throws Exception {
        com.everterra.next.worldgen.geography.GeographyEngine engine = new com.everterra.next.worldgen.geography.GeographyEngine(spot.worldSeed);
        com.everterra.next.worldgen.geography.GeographyConfig config = com.everterra.next.worldgen.geography.GeographyConfig.defaults();

        long oceanSeed = engine.seeds().oceanSeed();
        long seed = oceanSeed ^ 0x6A09E667F3BCC909L;
        double plateScale = config.oceanBasinSizeKm() * 1000.0 * 0.62;

        TectonicPlateGenerator gen =
            new TectonicPlateGenerator(seed, plateScale);
        Data[][] grid = new Data[SIDE][SIDE];
        int secondThirdSwitches = 0;
        double maxActualError = 0;

        for (int iz = 0; iz < SIDE; iz++) {
            for (int ix = 0; ix < SIDE; ix++) {
                int x = spot.x - RADIUS + ix * STEP;
                int z = spot.z - RADIUS + iz * STEP;
                Data d = api.sample(gen, seed, x, z);
                grid[iz][ix] = d;
                maxActualError = Math.max(maxActualError, Math.abs(d.pair12.boundary - d.actual.boundaryFactor()));
                maxActualError = Math.max(maxActualError, Math.abs(d.pair12.ridge - d.actual.ridgeFactor()));
                maxActualError = Math.max(maxActualError, Math.abs(d.pair12.trench - d.actual.trenchFactor()));
                maxActualError = Math.max(maxActualError, Math.abs(d.pair12.transform - d.actual.transformFactor()));
            }
        }

        int pairChanges = 0;
        int nearestChanges = 0;
        int thirdChanges = 0;
        int orderSwaps = 0;
        List<Edge> worst = new ArrayList<>();
        for (int iz = 0; iz < SIDE; iz++) {
            for (int ix = 0; ix < SIDE; ix++) {
                Data a = grid[iz][ix];
                if (ix + 1 < SIDE) {
                    Data b = grid[iz][ix + 1];
                    if (!samePlate(a.second, b.second)) secondThirdSwitches++;
                    if (!samePlate(a.nearest, b.nearest)) nearestChanges++;
                    if (!samePlate(a.third, b.third)) thirdChanges++;
                    if (samePlate(a.nearest, b.second) && samePlate(a.second, b.nearest)) orderSwaps++;
                    if (!a.pair12.id.equals(b.pair12.id)) pairChanges++;
                    addEdge(a, b, "X", worst);
                }
                if (iz + 1 < SIDE) {
                    Data b = grid[iz + 1][ix];
                    if (!samePlate(a.second, b.second)) secondThirdSwitches++;
                    if (!samePlate(a.nearest, b.nearest)) nearestChanges++;
                    if (!samePlate(a.third, b.third)) thirdChanges++;
                    if (samePlate(a.nearest, b.second) && samePlate(a.second, b.nearest)) orderSwaps++;
                    if (!a.pair12.id.equals(b.pair12.id)) pairChanges++;
                    addEdge(a, b, "Z", worst);
                }
            }
        }
        worst.sort(Comparator.comparingDouble(Edge::severity).reversed());

        System.out.printf("%nSEED=%d generator=%d type=%s center=(%d,%d)%n",
            spot.worldSeed, seed, spot.kind, spot.x, spot.z);
        System.out.printf("samples=%d maxPair12FormulaError=%.3e pair12Changes=%d nearestChanges=%d secondChanges=%d thirdChanges=%d orderSwaps=%d%n",
            SIDE * SIDE, maxActualError, pairChanges, nearestChanges, secondThirdSwitches, thirdChanges, orderSwaps);
        System.out.println("WORST NEIGHBOR EDGES: (pair12 versus pair13 field differences)");
        for (int i = 0; i < Math.min(12, worst.size()); i++) {
            Edge e = worst.get(i);
            System.out.printf(
                " %s (%d,%d)->(%d,%d) pair12 dB=%.3f dMotion=%.3f dN=%.1f | " +
                "A: 2nd=%s gap13/12=%.3f B12=%.3f B13=%.3f R12/T12/X12=%.2f/%.2f/%.2f " +
                "R13/T13/X13=%.2f/%.2f/%.2f | B: 2nd=%s gap13/12=%.3f B12=%.3f B13=%.3f " +
                "R12/T12/X12=%.2f/%.2f/%.2f R13/T13/X13=%.2f/%.2f/%.2f%n",
                e.axis, e.a.x, e.a.z, e.b.x, e.b.z,
                e.db, e.dm, e.dn,
                e.a.second, e.a.gap13over12, e.a.pair12.boundary, e.a.pair13.boundary,
                e.a.pair12.ridge, e.a.pair12.trench, e.a.pair12.transform,
                e.a.pair13.ridge, e.a.pair13.trench, e.a.pair13.transform,
                e.b.second, e.b.gap13over12, e.b.pair12.boundary, e.b.pair13.boundary,
                e.b.pair12.ridge, e.b.pair12.trench, e.b.pair12.transform,
                e.b.pair13.ridge, e.b.pair13.trench, e.b.pair13.transform
            );
        }

        System.out.println("CENTER CROSS (every 2 km):");
        for (int ix = 0; ix < SIDE; ix += 2) {
            Data d = grid[SIDE / 2][ix];
            System.out.printf(
                " x=%d nearest=%s second=%s third=%s gap13/12=%.3f | " +
                "B12=%.3f B13=%.3f R12/T12/X12=%.3f/%.3f/%.3f " +
                "R13/T13/X13=%.3f/%.3f/%.3f%n",
                d.x, d.nearest, d.second, d.third, d.gap13over12,
                d.pair12.boundary, d.pair13.boundary,
                d.pair12.ridge, d.pair12.trench, d.pair12.transform,
                d.pair13.ridge, d.pair13.trench, d.pair13.transform
            );
        }
    }

    static void addEdge(Data a, Data b, String axis, List<Edge> out) {
        double db = Math.abs(a.pair12.boundary - b.pair12.boundary);
        double da = Math.max(
            Math.abs(a.pair12.ridge - b.pair12.ridge),
            Math.max(Math.abs(a.pair12.trench - b.pair12.trench),
                     Math.abs(a.pair12.transform - b.pair12.transform))
        );
        double dot = Math.max(-1, Math.min(1,
            Math.abs(a.pair12.nx * b.pair12.nx + a.pair12.nz * b.pair12.nz)));
        double dn = Math.toDegrees(Math.acos(dot));
        if (db > .10 || da > .10 || dn > 30 || !samePlate(a.second, b.second)) {
            out.add(new Edge(axis, a, b, db, da, dn));
        }
    }

    private static boolean samePlate(PlateHit a, PlateHit b) {
        return a.x == b.x && a.z == b.z;
    }
    record Spot(long worldSeed, int x, int z, String kind) {}
    record PairId(long ax, long az, long bx, long bz) {
        static PairId of(long x, long z, long u, long v) {
            return x < u || (x == u && z <= v)
                ? new PairId(x, z, u, v) : new PairId(u, v, x, z);
        }
    }
    record PlateHit(long x, long z, double power, double gx, double gz, double vx, double vz) {}
    record Field(PairId id, double boundary, double ridge, double trench,
                 double transform, double nx, double nz) {}
    record Data(int x, int z, TectonicPlateGenerator.Sample actual,
                PlateHit nearest, PlateHit second, PlateHit third,
                double gap13over12, Field pair12, Field pair13) {}
    record Edge(String axis, Data a, Data b, double db, double dm, double dn) {
        double severity() { return Math.max(db, Math.max(dm, dn / 90.0)); }
    }

    static final class Access {
        final Method create, noise, power, gradient, cx, cz, vx, vz;

        Access() throws Exception {
            Class<?> gc = TectonicPlateGenerator.class;
            create = gc.getDeclaredMethod("createPlate", long.class, long.class);
            noise = gc.getDeclaredMethod("valueNoise", double.class, double.class, long.class);
            Class<?> pc = Class.forName(
                "com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator$Plate");
            power = pc.getDeclaredMethod("powerDistance", double.class, double.class);
            gradient = pc.getDeclaredMethod("gradient", double.class, double.class);
            cx = pc.getDeclaredMethod("centerX");
            cz = pc.getDeclaredMethod("centerZ");
            vx = pc.getDeclaredMethod("velocityX");
            vz = pc.getDeclaredMethod("velocityZ");
            for (Method m : new Method[]{create, noise, power, gradient, cx, cz, vx, vz}) {
                m.setAccessible(true);
            }
        }

        Data sample(TectonicPlateGenerator gen, long seed, int x, int z) throws Exception {
            var actual = gen.sample(x, z);
            double broad = SCALE * 2.2, detail = SCALE * .85;
            double wx = noise(x / broad, z / broad, seed ^ 0x243F6A8885A308D3L) * .72
                      + noise(x / detail, z / detail, seed ^ 0xBE5466CF34E90C6CL) * .28;
            double wz = noise(x / broad, z / broad, seed ^ 0x13198A2E03707344L) * .72
                      + noise(x / detail, z / detail, seed ^ 0xC0AC29B7C97C50DDL) * .28;
            double px = x + wx * SCALE * .20, pz = z + wz * SCALE * .20;
            long gx = (long)Math.floor(px / SCALE), gz = (long)Math.floor(pz / SCALE);

            List<PlateHit> hits = new ArrayList<>();
            for (long dz = -2; dz <= 2; dz++) {
                for (long dx = -2; dx <= 2; dx++) {
                    long ix = gx + dx, iz = gz + dz;
                    Object p = create.invoke(gen, ix, iz);
                    double ox = px - (double)cx.invoke(p), oz = pz - (double)cz.invoke(p);
                    double[] g = (double[])gradient.invoke(p, ox, oz);
                    hits.add(new PlateHit(ix, iz, (double)power.invoke(p, ox, oz),
                        (double)cx.invoke(p), (double)cz.invoke(p),
                        (double)vx.invoke(p), (double)vz.invoke(p)));
                }
            }
            hits.sort(Comparator.comparingDouble(PlateHit::power));
            PlateHit a = hits.get(0), b = hits.get(1), c = hits.get(2);
            Field f12 = field(gen, a, b, px, pz);
            Field f13 = field(gen, a, c, px, pz);
            double gap = (c.power - a.power) / Math.max(1e-9, b.power - a.power);
            return new Data(x, z, actual, a, b, c, gap, f12, f13);
        }

        Field field(TectonicPlateGenerator gen, PlateHit a, PlateHit b,
                    double px, double pz) throws Exception {
            Object pa = create.invoke(gen, a.x, a.z);
            Object pb = create.invoke(gen, b.x, b.z);
            double[] ga = (double[])gradient.invoke(pa, px - a.gx, pz - a.gz);
            double[] gb = (double[])gradient.invoke(pb, px - b.gx, pz - b.gz);
            double dx = gb[0] - ga[0], dz = gb[1] - ga[1];
            double len = Math.hypot(dx, dz), nx, nz, distance;
            if (len > 1e-9) {
                distance = Math.abs(b.power - a.power) / len;
                nx = -dx / len; nz = -dz / len;
            } else {
                dx = b.gx - a.gx; dz = b.gz - a.gz;
                len = Math.hypot(dx, dz);
                distance = Math.abs(b.power - a.power) / (2 * len);
                nx = dx / len; nz = dz / len;
            }
            double boundary = 1 - smooth(0, WIDTH, distance);
            double divergence = (b.vx - a.vx) * nx + (b.vz - a.vz) * nz;
            double divMotion = smooth(.12, .90, divergence);
            double convMotion = smooth(.12, .90, -divergence);
            double ridge = clamp(boundary * divMotion);
            double trench = clamp(boundary * convMotion);
            double transform = clamp(boundary * (1 - Math.max(divMotion, convMotion)));
            return new Field(PairId.of(a.x, a.z, b.x, b.z),
                boundary, ridge, trench, transform, nx, nz);
        }
        double noise(double x, double z, long seed) throws Exception {
            return (double)noise.invoke(null, x, z, seed);
        }
    }

    static double smooth(double a, double b, double v) {
        double t = clamp((v - a) / (b - a));
        return t * t * (3 - 2 * t);
    }
    static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
}
