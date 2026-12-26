package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.everterra.next.worldgen.geography.island.IslandMacroNetworkExperimentV87.*;

/** A diagnostic for plate topology. Neither an arm's dominant pair nor this verdict changes worldgen. */
public final class IslandMacroNetworkExperimentV88 {
    private static final double[] END_KM = {80, 160, 400};
    private static final String AMBIGUOUS = "AMBIGUOUS_PAIR";
    private static final GeographyConfig CONFIG = GeographyConfig.defaults();

    public static void main(String[] args) throws Exception {
        require(dominant(Map.of("a", 3, "b", 3)).equals(AMBIGUOUS), "Tie picked a plate pair");
        require(triangle(List.of("a|b", "a|c", "b|c")), "Triangle fixture rejected");
        require(!triangle(List.of("a|b", "a|c", "a|d")), "Star fixture accepted");
        require(!triangle(List.of("a|b", "a|b", "b|c")), "Duplicate fixture accepted");
        System.out.println("V88 PLATE JUNCTIONS | strata=20-80,20-160,20-400km");
        for (J junction : JUNCTIONS) {
            Inspector inspector = new Inspector(generator(junction.seed(), CONFIG));
            double[] bearings = java.util.Arrays.stream(junction.arms()).mapToDouble(A::bearing).toArray();
            audit("V87", junction.seed(), inspector, junction.x(), junction.z(), bearings, junction.type());
        }
        int discovered = 0;
        for (long seed : new long[]{42L, 123456789L, 86753090L}) {
            Inspector inspector = new Inspector(generator(seed, CONFIG));
            discovered += discover(seed, inspector);
        }
        require(discovered > 0, "Independent survey found no candidate junctions");
        System.out.printf("V88 COMPLETE fixtures=%d discovered=%d%n", JUNCTIONS.length, discovered);
    }

    private static void audit(String source, long seed, Inspector inspector, double x, double z,
                              double[] bearings, String type) throws Exception {
        System.out.printf(Locale.ROOT, "%nV88 %s seed=%d center=(%.2f,%.2f) type=%s%n", source, seed, x, z, type);
        List<String> referencePairs = null;
        boolean stableJunction = true;
        for (double end : END_KM) {
            List<String> pairs = new ArrayList<>();
            boolean allMotion = true;
            for (double bearing : bearings) {
                Map<String, Integer> votes = new LinkedHashMap<>();
                Map<String, Double> divergence = new HashMap<>();
                // Use a fixed spacing across the nested distance windows.
                for (double distance = 20; distance <= end; distance += 20) {
                    Plate sample = radial(inspector, x, z, bearing, distance);
                    votes.merge(sample.key(), 1, Integer::sum);
                    divergence.merge(sample.key(), sample.div(), Double::sum);
                }
                String pair = dominant(votes);
                int support = votes.getOrDefault(pair, 0);
                double mean = support == 0 ? Double.NaN : divergence.get(pair) / support;
                allMotion &= switch (type) {
                    case "RIDGE" -> mean >= .12;
                    case "TRENCH" -> mean <= -.12;
                    default -> true;
                };
                pairs.add(pair);
                System.out.printf(Locale.ROOT, "  arm=%6.2f end=%3.0f pair=%s support=%d/%d div=%+.3f votes=%s%n",
                        bearing, end, pair, support, (int) (end / 20), mean, votes);
            }
            String verdict = pairs.contains(AMBIGUOUS) ? AMBIGUOUS
                    : !triangle(pairs) ? "NON_TRIANGULAR" : !allMotion ? "MOTION_MISMATCH" : "COHERENT";
            System.out.printf(Locale.ROOT, "  window=20-%.0f verdict=%s%n", end, verdict);
            if (referencePairs == null) referencePairs = pairs;
            stableJunction &= verdict.equals("COHERENT") && referencePairs.equals(pairs);
        }
        System.out.printf("  stable_across_windows=%s%n", stableJunction);
    }

    private static int discover(long seed, Inspector inspector) throws Exception {
        int count = 0;
        Set<Set<String>> visited = new HashSet<>();
        for (int z = -8000; z < 8000; z += 1000) {
            for (int x = -8000; x < 8000; x += 1000) {
                Cell cell = new Cell(x, z, 1000);
                Set<String> cornerPlates = corners(inspector, cell);
                if (cornerPlates.size() != 3 || visited.contains(cornerPlates)) continue;
                while (cell.size() > 16) {
                    Cell child = threePlateChild(inspector, cell);
                    if (child == null) break;
                    cell = child;
                }
                double centerX = cell.x() + cell.size() / 2;
                double centerZ = cell.z() + cell.size() / 2;
                double[] arms = armBearings(inspector, centerX, centerZ, cornerPlates);
                if (arms == null) continue;
                visited.add(cornerPlates);
                audit("DISCOVERED", seed, inspector, centerX, centerZ, arms, "MIXED");
                count++;
            }
        }
        return count;
    }

    private static Set<String> corners(Inspector inspector, Cell cell) throws Exception {
        Set<String> plates = new HashSet<>();
        for (double dz : new double[]{0, cell.size()}) {
            for (double dx : new double[]{0, cell.size()}) {
                plates.add(inspector.sample((cell.x() + dx) * 1000, (cell.z() + dz) * 1000).a().id());
            }
        }
        return plates;
    }

    private static Cell threePlateChild(Inspector inspector, Cell cell) throws Exception {
        double half = cell.size() / 2;
        for (double dz : new double[]{0, half}) {
            for (double dx : new double[]{0, half}) {
                Cell child = new Cell(cell.x() + dx, cell.z() + dz, half);
                if (corners(inspector, child).size() == 3) return child;
            }
        }
        return null;
    }

    private static double[] armBearings(Inspector inspector, double x, double z, Set<String> ids) throws Exception {
        Map<String, Direction> closest = new LinkedHashMap<>();
        for (int bearing = 0; bearing < 360; bearing += 3) {
            Plate pair = radial(inspector, x, z, bearing, 80);
            if (!ids.contains(pair.a().id()) || !ids.contains(pair.b().id())) continue;
            double radians = Math.toRadians(bearing);
            double alignment = Math.abs(Math.cos(radians) * pair.nx() + Math.sin(radians) * pair.nz());
            Direction current = closest.get(pair.key());
            if (current == null || alignment < current.alignment()) {
                closest.put(pair.key(), new Direction(bearing, alignment));
            }
        }
        if (!triangle(List.copyOf(closest.keySet()))) return null;
        return closest.values().stream().mapToDouble(Direction::bearing).toArray();
    }

    private static Plate radial(Inspector inspector, double x, double z, double bearing, double km) throws Exception {
        double angle = Math.toRadians(bearing);
        return inspector.sample(Math.round((x + km * Math.cos(angle)) * 1000),
                Math.round((z + km * Math.sin(angle)) * 1000));
    }

    private static String dominant(Map<String, Integer> votes) {
        int max = votes.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> leaders = votes.entrySet().stream().filter(vote -> vote.getValue() == max)
                .map(Map.Entry::getKey).toList();
        return leaders.size() == 1 ? leaders.getFirst() : AMBIGUOUS;
    }

    private static boolean triangle(List<String> pairs) {
        if (pairs.size() != 3 || new HashSet<>(pairs).size() != 3) return false;
        Map<String, Integer> degrees = new HashMap<>();
        for (String pair : pairs) {
            String[] plates = pair.split("\\|", -1);
            if (plates.length != 2 || plates[0].equals(plates[1])) return false;
            for (String plate : plates) degrees.merge(plate, 1, Integer::sum);
        }
        return degrees.size() == 3 && degrees.values().stream().allMatch(degree -> degree == 2);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Cell(double x, double z, double size) {}
    private record Direction(double bearing, double alignment) {}
}
