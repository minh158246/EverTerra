package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.water.WaterClock;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import java.nio.file.Path;

public final class OceanCirculationDiagnostics {
    private static final long WORLD_SEED = -3533921967243520660L;

    private OceanCirculationDiagnostics() {}

    public static void main(String[] args) throws Exception {
        checkContinuousAndSeeded();
        checkLandAndStrait();
        checkGyres();
        checkThermalFronts();
        checkVortexClock();
        checkVortices();
        checkMeasuredVortexColumns();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        checkGeneratedWorld();
        if (args.length == 1) {
            var model = OceanCurrentWorld.createModel(WORLD_SEED, PlanetTerrainDensity.SCATTERED_RANGES_HEIGHT);
            OceanCurrentMap.write(Path.of(args[0]), model, WORLD_SEED, 0, 0, 192);
            System.out.println("Ocean current map: " + args[0]);
        }
    }

    private static void checkContinuousAndSeeded() {
        var model = new OceanCirculation(42, (x, z) -> 80);
        var sameSeed = new OceanCirculation(42, (x, z) -> 80);
        var otherSeed = new OceanCirculation(43, (x, z) -> 80);
        sameSeed.prepare(-96, -48, 160);
        require(model.sample(-96.1, -48.5).equals(sameSeed.samplePrepared(-96.1, -48.5)),
                "async preparation and separate instances agree");
        require(!model.sample(12_000, 22_400).equals(otherSeed.sample(12_000, 22_400)),
                "currents change with seed");
        for (int x = -160; x <= 160; x += 16) {
            var a = model.sample(x - 0.01, 17_800.5);
            var b = model.sample(x + 0.01, 17_800.5);
            require(Math.hypot(a.vx() - b.vx(), a.vz() - b.vz()) < 0.001, "no chunk or lattice discontinuity");
        }
        System.out.println("PASS ocean field reproducibility, seed variation and chunk seams");
    }

    private static void checkLandAndStrait() {
        var coast = new OceanCirculation(42, (x, z) -> Math.min(80, x / 8.0));
        require(coast.sample(-1, 17_800).speed() == 0, "land remains still at the shore");
        var along = coast.sample(48, 17_800);
        require(Math.abs(along.vz()) > Math.abs(along.vx()) * 4 && along.speed() > 0.02,
                "the continental margin turns flow along the coast");

        var strait = new OceanCirculation(42, (x, z) -> {
            double bank = 380 + Math.max(0, Math.abs(z - 17_800) - 900);
            return Math.min(70, (bank - Math.abs(x)) / 7);
        });
        var passage = strait.sample(290, 17_800);
        require(Math.abs(passage.vz()) > Math.abs(passage.vx()) * 4,
                "the narrow passage guides a defined downstream heading");
        double x = 290;
        double z = 17_800;
        for (int step = 0; step < 30; step++) {
            var flow = strait.sample(x, z);
            require(flow.speed() > 0.005, "tracked streamline keeps moving through the wet passage");
            x += 36 * flow.vx() / flow.speed();
            z += 36 * flow.vz() / flow.speed();
            require(strait.depth((int) x, (int) z) > 0, "tracked streamline stays off land");
        }
        require(Math.abs(z - 17_800) > 900, "tracked flow exits the narrow section");
        System.out.println("PASS coastal turning and a continuous streamline through a strait");
    }

    private static void checkGyres() {
        var model = new OceanCirculation(42, (x, z) -> 80);
        boolean warm = false;
        boolean cold = false;
        boolean loop = false;
        for (int z = -45_000; z <= 49_000; z += 4_700) {
            for (int x = -50_000; x <= 50_000; x += 5_000) {
                var flow = model.sample(x, z);
                require(Double.isFinite(flow.speed()) && flow.speed() <= 0.126, "bounded current speed");
                warm |= flow.thermalAnomaly() > 0.025;
                cold |= flow.thermalAnomaly() < -0.025;
                if (!loop && flow.speed() > 0.03) {
                    loop = returnsToStart(model, x, z);
                }
            }
        }
        require(warm && cold, "both warm and cold transport occur");
        require(loop, "an offshore streamline forms a closed gyre");
        System.out.println("PASS offshore gyre, warm transport and cold transport");
    }

    private static void checkThermalFronts() {
        var warm = new OceanCirculation.Flow(0.01, 0.07, 0.035);
        var cold = new OceanCirculation.Flow(-0.01, -0.06, -0.032);
        require(warm.band() == OceanCirculation.ThermalBand.WARM
                && cold.band() == OceanCirculation.ThermalBand.COLD, "opposite effects match the thermal legend");
        require(OceanWhirlpools.convergence(warm, cold, 0, 1) > 0.05, "opposing thermal streams form a front");
        require(OceanWhirlpools.convergence(cold, warm, 0, 1) == 0, "streams moving apart make no whirlpool");
        require(OceanWhirlpools.convergence(warm, new OceanCirculation.Flow(0.03, -0.06, 0.03), 0, 1) == 0,
                "currents of the same thermal band make no whirlpool");
        require(OceanWhirlpools.convergence(warm, cold, 1, 0) <= 0.01,
                "thermal contrast alone does not turn transverse flow into a strong whirlpool");

        var eddy = new OceanWhirlpools.Whirlpool(200, -160, 16, 1, 1);
        var east = eddy.apply(warm, 207, -159.5);
        var west = eddy.apply(warm, 194, -159.5);
        require(east.vx() < 0 && west.vx() > 0 && east.vz() > 0 && west.vz() < 0,
                "whirlpool applies inward acceleration and consistent rotation on both sides");
        require(eddy.apply(warm, 230, -159.5).equals(warm), "whirlpool leaves the long ocean route intact outside its radius");
        require(Math.abs(east.thermalAnomaly()) < Math.abs(warm.thermalAnomaly())
                && east.speed() <= 0.125, "mixing weakens thermal exposure and keeps speed bounded");
        System.out.println("PASS hot and cold current bands, converging front and bounded whirlpool motion");
    }

    private static void checkMeasuredVortexColumns() {
        for (int column : new int[]{6, 12, 30, 60, 120}) {
            double last = 0;
            for (double power : new double[]{0.25, 0.45, 0.65, 0.85, 1.0}) {
                var f = new OceanWhirlpools.Whirlpool(0, 0, 10, 1, power, column, OceanWhirlpools.MAX_SURFACE_DROP);
                require(f.columnReach() > last && f.columnReach() <= column - 1, "depth-scaled strength with bottom clearance");
                require(f.depth() + f.reach() <= f.columnReach() + 1e-6, "funnel and active column stay above floor");
                require(f.velocity(0.5, 0.5, f.reach() * 0.5).y() < 0, "deep downdraft persists halfway into active column");
                require(f.velocity(0.5, 0.5, f.reach()).y() == 0, "flow fades before seabed");
                last = f.columnReach();
            }
        }
        var deep = new OceanWhirlpools.Whirlpool(0,0,10,1,0.91,40,OceanWhirlpools.MAX_SURFACE_DROP);
        require(deep.columnReach() >= 30 && deep.depth() + deep.reach() >= 30, "strong eddy reaches most of a deep water column");
        for (int column : new int[]{12,38,60,110}) {
            var full = new OceanWhirlpools.Whirlpool(0,0,22,1,1.0,column,OceanWhirlpools.MAX_SURFACE_DROP);
            require(full.depth() >= column*0.74 && full.depth() <= column*0.76, "full power surface follows measured column");
        }
        for (double power : new double[]{0.21,0.45,0.65,0.80,0.91,1.0}) {
            var f = new OceanWhirlpools.Whirlpool(0,0,10,1,power,40,OceanWhirlpools.MAX_SURFACE_DROP);
            double spin = 2.0 * (0.042 + 0.190 * power) * 1.60 * (1 - 0.38*0.38);
            double down = 2.0 * (0.013 + 0.32 * power*power);
            require(Math.abs(f.velocity(0.5+0.38*f.radius(),0.5,0).z()-spin)<1e-8,"double spin at each strength");
            require(Math.abs(f.velocity(0.5,0.5,0).y()+down)<1e-8,"double axial downflow at each strength");
        }
        System.out.println("PASS measured vortex depth, double spin/downflow and bottom clearance");
    }

    private static void checkVortexClock() {
        double rain = WaterClock.forcing(1, 0);
        double storm = WaterClock.forcing(1, 1);
        var calm = WaterClock.calm(999_930);
        var raining = calm.advance(calm.tick() + 360, rain);
        var high = raining.advance(raining.tick() + 600, storm);
        var easing = high.advance(high.tick() + 100, 0);
        var clear = easing.advance(easing.tick() + 3000, 0);
        require(rain > 0 && rain < storm && storm == 1 && WaterClock.forcing(0, 0) == 0, "weather bounds");
        require(Math.abs(calm.spinFactor() - 1.6) < 1e-10 && raining.spinFactor() > calm.spinFactor()
                && high.spinFactor() > raining.spinFactor() && high.spinFactor() <= 2.289,
                "storm spin gain");
        require(easing.energy() > 0 && easing.energy() < high.energy() && clear.energy() == 0,
                "storm memory and return to calm");
        var stepped = calm;
        for (int i = 0; i < 96; i++) {
            var next = stepped.advance(stepped.tick() + 10, i < 36 ? rain : storm);
            double phase = next.spinTicks() - stepped.spinTicks();
            require(phase >= 16 && phase <= 22.89, "continuous phase across weather changes and tick one million");
            stepped = next;
        }
        require(Math.abs(stepped.spinTicks() - high.spinTicks()) < 1e-7
                && Math.abs(stepped.energy() - high.energy()) < 1e-9, "arrival independent of sampling frequency");
        require(stepped.advance(stepped.tick(), 0).equals(stepped), "paused ticks");
        System.out.println("PASS vortex clear/rain/thunder, phase continuity, decay and unseen time");
    }

    private static void checkVortices() {
        int wideWeak = 0, smallStrong = 0;
        for (long seed : new long[]{42L, -4248324556238751128L, Long.MAX_VALUE}) {
            for (int i = -256; i < 256; i++) {
                int x = i * 512, z = -16, spin = (i & 1) == 0 ? 1 : -1;
                var f = OceanWhirlpools.profile(seed, x, z, spin, 0.031);
                require(f.equals(OceanWhirlpools.profile(seed, x, z, spin, 0.031)), "repeatable eddy");
                require(!f.equals(OceanWhirlpools.profile(seed + 1, x, z, spin, 0.031)), "seed-dependent profile");
                if (f.radius() > 20 && f.strength() < 0.45) wideWeak++;
                if (f.radius() < 15 && f.strength() > 0.75) smallStrong++;
                double cx = x + 0.5, cz = z + 0.5;
                require(f.depth() > 0 && f.depth() <= OceanWhirlpools.MAX_SURFACE_DROP && f.drop(cx, cz) == f.depth(), "bounded depression");
                require(f.drop(cx + f.radius(), cz) == 0 && f.velocity(cx, cz, f.reach()).y() == 0,
                        "edge and lower cutoff");
                require(Math.abs(f.drop(x - 1e-6, z) - f.drop(x + 1e-6, z)) < 1e-4,
                        "continuous mesh across negative and positive chunk edges");
                var v = f.velocity(cx + f.radius() * 0.25, cz, 0);
                var rain = f.velocity(cx + f.radius() * 0.25, cz, 0, 0.38);
                var storm = f.velocity(cx + f.radius() * 0.25, cz, 0, 1);
                require(storm.z() * spin > rain.z() * spin && rain.z() * spin > v.z() * spin
                        && storm.y() < rain.y() && rain.y() < v.y() && storm.x() < rain.x() && rain.x() < v.x(),
                        "stronger storm motion with preserved handedness");
                require(f.velocity(cx + f.radius(), cz, 0, 1).equals(f.velocity(cx, cz, f.reach(), 1))
                        && f.velocity(cx, cz, f.reach(), 1).y() == 0, "storm stays inside bounds");
                require(v.x() < 0 && v.y() < 0 && v.z() * spin > 0, "converging spiral");
                require(f.velocity(cx + 1, cz, f.reach() * 0.8).x() > 0, "outflow below throat");
                require(f.velocity(cx, cz, 0).y() < v.y(), "downdraft remains at zero horizontal speed");
            }
        }
        require(wideWeak > 0 && smallStrong > 0, "width and power vary independently");
        System.out.printf("PASS 1536 seeded vortex profiles, wide/weak=%d small/strong=%d%n", wideWeak, smallStrong);
    }

    private static boolean returnsToStart(OceanCirculation model, double originX, double originZ) {
        double x = originX;
        double z = originZ;
        double farthest = 0;
        for (int step = 0; step < 280; step++) {
            var start = model.sample(x, z);
            double speed = start.speed();
            if (speed < 0.004) return false;
            var midpoint = model.sample(x + 225 * start.vx() / speed, z + 225 * start.vz() / speed);
            speed = midpoint.speed();
            if (speed < 0.004) return false;
            x += 450 * midpoint.vx() / speed;
            z += 450 * midpoint.vz() / speed;
            double distance = Math.hypot(x - originX, z - originZ);
            farthest = Math.max(farthest, distance);
            if (farthest > 8_000 && distance < 780) return true;
        }
        return false;
    }

    private static void checkGeneratedWorld() {
        var model = OceanCurrentWorld.createModel(WORLD_SEED, PlanetTerrainDensity.SCATTERED_RANGES_HEIGHT);
        int land = 0;
        int moving = 0;
        double strongest = 0;
        int oceanX = 0;
        int oceanZ = 0;
        for (int z = -36_000; z <= 36_000; z += 3_000) {
            for (int x = -36_000; x <= 36_000; x += 3_000) {
                var flow = model.sample(x, z);
                double depth = model.depth(x, z);
                if (depth <= 0) {
                    require(flow.speed() == 0, "generated continents have no ocean flow");
                    land++;
                }
                if (flow.speed() > 0.02) moving++;
                if (depth > 36 && flow.speed() > strongest) {
                    strongest = flow.speed();
                    oceanX = x;
                    oceanZ = z;
                }
            }
        }
        require(land > 60 && moving > 100, "representative seed has land and moving ocean");
        System.out.printf("PASS generated terrain seed=%d land=%d moving=%d liveOcean=(%d,%d) speed=%.4f%n",
                WORLD_SEED, land, moving, oceanX, oceanZ, strongest);
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException(reason);
    }
}
