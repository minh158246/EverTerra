package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.worldgen.geography.hydrology.HydrologyMap.Cell;
import net.minecraft.util.Mth;

/** Block-scale cross section of a routed stream or river reach. */
final class AlpineChannel {
    record Section(int water, int depth, double downstreamX, double downstreamZ,
                   double along, double towardCenterX, double towardCenterZ) {
        double centerDistance() {
            return Math.hypot(towardCenterX, towardCenterZ);
        }
    }

    record Bank(int grade, double distance, double blend, double rise, int shoreX, int shoreZ) {
        int surface(int original, int water) {
            double toe = water + 0.18 + rise * Math.max(0, distance - 0.70);
            return Math.min(original, Math.max(original - 27, Mth.floor(Mth.lerp(blend, toe, original))));
        }
    }

    private final double startX;
    private final double startZ;
    private final double dx;
    private final double dz;
    private final double length;
    private final double startWidth;
    private final double endWidth;
    private final double startWater;
    private final double endWater;
    private final double bend;
    private final double sweep;
    private final boolean sideChannel;
    private final boolean mouthFork;
    private final int forkSide;
    private final double forkEnd;
    private final boolean curved;
    private final boolean broadMeanders;
    private final int bankDepth;
    private final int margin;

    AlpineChannel(Cell from, Cell to, int sea) {
        this(from, to, sea, false);
    }

    AlpineChannel(Cell from, Cell to, int sea, boolean valleyRivers) {
        this(from, to, sea, valleyRivers, false);
    }

    AlpineChannel(Cell from, Cell to, int sea, boolean valleyRivers, boolean terrainSurvey) {
        this(from, to, sea, valleyRivers, terrainSurvey, false);
    }

    AlpineChannel(Cell from, Cell to, int sea, boolean valleyRivers, boolean terrainSurvey, boolean broadMeanders) {
        this(from, to, sea, valleyRivers, terrainSurvey, broadMeanders, null);
    }

    @FunctionalInterface
    interface Terrain {
        double height(int x, int z);
    }

    @FunctionalInterface
    interface Sea {
        boolean contains(int x, int z);
    }

    AlpineChannel(Cell from, Cell to, int sea, boolean valleyRivers, boolean terrainSurvey, boolean broadMeanders, Terrain terrain) {
        this(from, to, sea, valleyRivers, terrainSurvey, broadMeanders, terrain,
                terrain == null ? null : (x, z) -> terrain.height(x, z) < sea - 1.15);
    }

    AlpineChannel(Cell from, Cell to, int sea, boolean valleyRivers, boolean terrainSurvey,
                  boolean broadMeanders, Terrain terrain, Sea marineWater) {
        this(from,to,sea,valleyRivers,terrainSurvey,broadMeanders,terrain,marineWater,0,0);
    }

    AlpineChannel(Cell from, Cell to, int sea, boolean valleyRivers, boolean terrainSurvey,
                  boolean broadMeanders, Terrain terrain, Sea marineWater,double mountainStart,double mountainEnd) {
        this.broadMeanders = broadMeanders;
        curved = terrain != null;
        double sway = terrainSurvey ? 1.4 : valleyRivers ? 1 : 0;
        startX = from.blockX() + offset(from, sea, false, sway, broadMeanders);
        startZ = from.blockZ() + offset(from, sea, true, sway, broadMeanders);
        dx = to.blockX() + offset(to, sea, false, sway, broadMeanders) - startX;
        dz = to.blockZ() + offset(to, sea, true, sway, broadMeanders) - startZ;
        length = Math.hypot(dx, dz);
        double drop = Math.max(0, from.filledMeters() - to.filledMeters());
        double lowGradient = 1 - Mth.clamp(drop / 5, 0, 1);
        int startCatchment = from.contributingLandCells();
        int endCatchment = Math.max(startCatchment, to.contributingLandCells());
        if (broadMeanders) endCatchment = Math.min(endCatchment, startCatchment + Math.max(2, startCatchment / 3));
        double wideStart=curved && startCatchment <= 3 ? 1.5 : width(startCatchment, valleyRivers, terrainSurvey, broadMeanders);
        double wideEnd=width(endCatchment, valleyRivers, terrainSurvey, broadMeanders);
        startWidth=Mth.lerp(mountainStart,wideStart,Math.min(wideStart,mountainWidth(startCatchment)));
        endWidth=Mth.lerp(mountainEnd,wideEnd,Math.min(wideEnd,mountainWidth(endCatchment)));
        startWater = grade(from, sea, terrainSurvey && !broadMeanders);
        endWater = Math.min(startWater, grade(to, sea, terrainSurvey && !broadMeanders));
        long seed = Mth.getSeed(from.blockX(), 0, from.blockZ());
        double phase = from.blockX() / 78.0 - from.blockZ() / 96.0;
        double oldBend = broadMeanders ? 4.0 * lowGradient * Math.sin(phase)
                : (seed < 0 ? -1 : 1) * (valleyRivers ? 0.35 + 0.9 * lowGradient : 0.8 + 3.0 * lowGradient);
        double preferred = 0;
        if (curved) {
            double left = heightAt(terrain, 0.38, 10) + heightAt(terrain, 0.68, 10);
            double right = heightAt(terrain, 0.38, -10) + heightAt(terrain, 0.68, -10);
            preferred = Mth.clamp((right - left) * 0.8, -9, 9);
        }
        double bendLimit = Math.min(10, length * 0.32);
        bend = curved ? Mth.clamp((preferred + 4.2 * Math.sin(phase * 1.43)) *
                (0.48 + 0.52 * lowGradient), -bendLimit, bendLimit) : oldBend;
        sweep = curved ? Math.min(3.5,length*.12) * lowGradient * Math.cos(phase * 1.8 + 0.55) : 0;
        bankDepth = terrainSurvey ? 3 : valleyRivers ? 2 : 1;
        margin = curved ? 68 : broadMeanders ? 37 : terrainSurvey ? 22 : 19;
        boolean coastalOutlet = broadMeanders && eligibleMouth(from, to, sea, curved);
        int side = coastalOutlet ? 1 : 0;
        double end = 1;
        if (coastalOutlet && curved) {
            side = 0;
            for (double trial : new double[]{1.05, 1.23, 1.43}) {
                var left = point(trial, endWidth + 15);
                var right = point(trial, -endWidth - 15);
                boolean leftSea = marineWater.contains(left.x(), left.z());
                boolean rightSea = marineWater.contains(right.x(), right.z());
                if (leftSea || rightSea) {
                    side = leftSea && (!rightSea || terrain.height(left.x(), left.z()) <= terrain.height(right.x(), right.z()))
                            ? 1 : -1;
                    end = trial;
                    break;
                }
            }
        }
        forkSide = side;
        forkEnd = end;
        mouthFork = side != 0;
        sideChannel = Math.max(mountainStart,mountainEnd)<.25 && (!terrainSurvey || broadMeanders)
                && from.contributingLandCells() >= (broadMeanders ? 120 : valleyRivers ? 135 : 85) && from.elevationMeters() < sea + 34
                && drop < 1.25 && (seed & 3) == 0;
    }

    static boolean eligibleMouth(Cell from, Cell to, int sea, boolean curved) {
        return to.ecosystem().habitat() == FreshwaterEcology.Habitat.OCEAN
                && from.elevationMeters() <= sea + (curved ? 24 : 12)
                && from.contributingLandCells() >= (curved ? 11 : 26);
    }

    private double heightAt(Terrain terrain, double along, double lateral) {
        var point = point(along, lateral);
        return terrain.height(point.x(), point.z());
    }

    record Point(int x, int z) {}

    Point point(double along, double lateral) {
        double inverse = length < 0.01 ? 0 : 1 / length;
        return new Point((int) Math.round(startX + along * dx + lateral * dz * inverse),
                (int) Math.round(startZ + along * dz - lateral * dx * inverse));
    }

    boolean hasMouthFork() {
        return mouthFork;
    }

    double centerOffset(double along) {
        return 4 * along * (1 - along) * (bend + sweep * (2 * along - 1));
    }

    double forkOffset(double along) {
        double width = Mth.lerp(Math.min(1, along), startWidth, endWidth);
        if (!curved) return (width + 9) * along;
        double split = Mth.clamp((along - 0.12) / (forkEnd - 0.12), 0, 1);
        return centerOffset(Math.min(1, along)) + forkSide * (width + 15) * split * split * (3 - 2 * split);
    }

    Point forkSea() {
        return point(forkEnd, forkOffset(forkEnd));
    }

    private static double offset(Cell node, int sea, boolean north, double sway, boolean broadMeanders) {
        if (!broadMeanders) return sway * meander(node, sea, north);
        double altitude = node.elevationMeters() - sea;
        double envelope = Mth.clamp(altitude / 18, 0, 1) * (1 - 0.70 * Mth.clamp((altitude - 48) / 105, 0, 1));
        double phase = north ? node.blockZ() / 41.0 + node.blockX() / 52.0
                : node.blockX() / 37.0 - node.blockZ() / 48.0;
        return envelope * (12 * Math.sin(phase) + 3 * Math.sin(phase * 1.85 + 0.73));
    }

    private static double grade(Cell node, int sea, boolean terrainSurvey) {
        double stage = terrainSurvey ? Math.min(node.filledMeters(), node.elevationMeters() + 2) : node.filledMeters();
        return Math.max(sea - 1, stage - 2);
    }

    private static double meander(Cell point, int sea, boolean north) {
        // The displacement belongs to the node. Incoming and outgoing reaches meet at the same bend.
        double altitude = point.elevationMeters() - sea;
        double envelope = Mth.clamp(altitude / 20, 0, 1) * (1 - 0.77 * Mth.clamp((altitude - 45) / 80, 0, 1));
        double phase = north ? point.blockZ() / 27.0 + point.blockX() / 43.0
                : point.blockX() / 22.0 - point.blockZ() / 36.0;
        return 9 * envelope * Math.sin(phase);
    }

    boolean touches(int minX, int minZ, int maxX, int maxZ) {
        double reach = Math.max(startWidth, endWidth) + Math.abs(bend) + Math.abs(sweep);
        if (curved) reach += 16;
        if (mouthFork || sideChannel) reach = margin;
        return maxX >= startX + Math.min(0, dx) - reach && minX <= startX + Math.max(0, dx) + reach
                && maxZ >= startZ + Math.min(0, dz) - reach && minZ <= startZ + Math.max(0, dz) + reach;
    }

    Section sample(int x, int z) {
        double offsetX = x - startX;
        double offsetZ = z - startZ;
        // Reject distant columns before projecting onto the center line.
        if (offsetX < Math.min(0, dx) - margin || offsetX > Math.max(0, dx) + margin
                || offsetZ < Math.min(0, dz) - margin || offsetZ > Math.max(0, dz) + margin) return null;
        double projection = length < 0.01 ? 0 : (offsetX * dx + offsetZ * dz) / (length * length);
        double along = Mth.clamp(projection, 0, 1);
        double normalX = length < 0.01 ? 0 : dz / length;
        double normalZ = length < 0.01 ? 1 : dx / length;
        double arch = 4 * along * (1 - along);
        double crossX = offsetX - along * dx;
        double crossZ = offsetZ - along * dz;
        double center = centerOffset(along);
        double derivative = (4 - 8 * along) * (bend + sweep * (2 * along - 1)) + arch * 2 * sweep;
        double distance = Math.hypot(crossX - normalX * center, crossZ + normalZ * center);
        double width = Mth.lerp(along, startWidth, endWidth);
        int water = Mth.floor(Mth.lerp(along, startWater, endWater));
        double inside = 0;
        if (curved && distance <= width * 1.12) {
            inside = innerBank(along, crossX * normalX - crossZ * normalZ - center);
            width = waterWidth(width, inside, x, z);
        }
        if (distance <= width) {
            int depth = distance > width * 0.72 ? bankDepth
                    : Mth.clamp(1 + (int) (width / 1.8), Math.max(2, bankDepth), broadMeanders ? 7 : 5);
            if (curved) {
                int channelDepth = Mth.clamp(2 + (int) (width * 0.28), 2, 7);
                double across = distance / width;
                double trough = Math.pow(1 - across * across, 0.7 + 1.55 * Math.max(0, inside));
                depth = 1 + Mth.floor((channelDepth - 1) * trough);
            }
            return section(water, depth, along, crossX, crossZ, normalX, normalZ, center, derivative);
        }
        if (mouthFork) {
            double forkAlong = Mth.clamp(projection, 0, forkEnd);
            double fork = forkOffset(forkAlong);
            double armX = offsetX - forkAlong * dx;
            double armZ = offsetZ - forkAlong * dz;
            double armDistance = Math.hypot(armX - normalX * fork, armZ + normalZ * fork);
            if (armDistance <= Math.max(2.5, width * 0.36)) {
                double forkDerivative = curved
                        ? (forkOffset(forkAlong + 0.001) - forkOffset(forkAlong - 0.001)) / 0.002
                        : width + 9 + along * (endWidth - startWidth);
                return section(water, 3, along, armX, armZ, normalX, normalZ, fork, forkDerivative);
            }
        }
        if (sideChannel) {
            // Short lowland side arms leave gravel-bar space and rejoin at both ends.
            double offset = bend - Math.copySign(width + 4, bend);
            double outerDistance = Math.hypot(crossX - normalX * offset * arch, crossZ + normalZ * offset * arch);
            if (outerDistance <= 1.5) {
                return section(water, 1, along, crossX, crossZ, normalX, normalZ,
                        offset * arch, offset * (4 - 8 * along));
            }
        }
        return null;
    }

    Bank bank(int x, int z) {
        if (!curved || length < 0.01) return null;
        double offsetX = x - startX;
        double offsetZ = z - startZ;
        if (offsetX < Math.min(0, dx) - margin || offsetX > Math.max(0, dx) + margin
                || offsetZ < Math.min(0, dz) - margin || offsetZ > Math.max(0, dz) + margin) return null;
        double projection = (offsetX * dx + offsetZ * dz) / (length * length);
        double along = Mth.clamp(projection, 0, 1);
        double center = centerOffset(along);
        double normalX = dz / length;
        double normalZ = dx / length;
        double crossX = offsetX - along * dx;
        double crossZ = offsetZ - along * dz;
        double lateral = crossX * normalX - crossZ * normalZ - center;
        double width = Mth.lerp(along, startWidth, endWidth);
        double inside = innerBank(along, lateral);
        width = waterWidth(width, inside, x, z);
        int grade = Mth.floor(Mth.lerp(along, startWater, endWater));
        var main = bank(x, z, crossX - center * normalX, crossZ + center * normalZ, width, inside, grade);
        Bank branch = null;
        if (mouthFork) {
            double forkAlong = Mth.clamp(projection, 0, forkEnd);
            double fork = forkOffset(forkAlong);
            branch = bank(x, z, offsetX - forkAlong * dx - fork * normalX,
                    offsetZ - forkAlong * dz + fork * normalZ, Math.max(2.5, width * 0.36), 0, grade);
        }
        if (sideChannel) {
            double offset = (bend - Math.copySign(width + 4, bend)) * 4 * along * (1 - along);
            var side = bank(x, z, crossX - offset * normalX, crossZ + offset * normalZ, 1.5, 0, grade);
            if (side != null && (branch == null || side.blend() < branch.blend())) branch = side;
        }
        return main == null || branch != null && branch.blend() < main.blend() ? branch : main;
    }

    private static Bank bank(int x, int z, double acrossX, double acrossZ, double width, double inside, int grade) {
        double radius = Math.hypot(acrossX, acrossZ);
        double distance = radius - width;
        if (distance <= 0 || distance >= 16) return null;
        double texture = shoreVariation(x, z);
        double shelf = Math.min(13.6, 3.4 + width * (0.19 + 0.38 * Math.max(0, inside))) + 2.1 * texture;
        double fraction = distance / shelf;
        if (fraction >= 1) return null;
        // Stay low beside the water and rejoin the natural grade gradually at the top.
        double blend = fraction * fraction * (3 - 2 * fraction);
        double rise = 0.60 - 0.31 * inside + 0.22 * texture;
        double toShore = (distance + Math.min(1.15, width * 0.5)) / radius;
        return new Bank(grade, distance, blend, rise, Mth.floor(x + 0.5 - acrossX * toShore),
                Mth.floor(z + 0.5 - acrossZ * toShore));
    }

    static double shoreVariation(int x, int z) {
        return 0.62 * Math.sin(x * 0.106 + z * 0.083)
                + 0.38 * Math.sin(x * 0.281 - z * 0.216) * Math.cos(x * 0.114 + z * 0.193);
    }

    private double innerBank(double along, double lateral) {
        // The turn's signed curvature selects the deposition side. Fade at shared junctions.
        double curvature = -8 * bend + 24 * sweep * (1 - 2 * along);
        return Math.signum(lateral) * Mth.clamp(curvature / 60, -1, 1) * (4 * along * (1 - along));
    }

    private static double waterWidth(double width, double inside, int x, int z) {
        double variation = 0.60 * Math.sin(x * 0.12 + z * 0.19) * Math.cos(z * 0.14 - x * 0.10)
                + 0.40 * Math.sin(x * 0.36 - z * 0.29);
        return width * (1 + 0.063 * inside + 0.056 * variation);
    }

    static int connectingBed(int bed, int water, int nextWater) {
        // Keep shared wet volume at steep steps without carving shafts through cliffs.
        return Math.min(bed, Math.max(water - 12, nextWater - 1));
    }

    private Section section(int water, int depth, double along, double crossX, double crossZ,
                            double normalX, double normalZ, double lateralOffset, double bendDerivative) {
        return new Section(water, depth, dx + normalX * bendDerivative, dz - normalZ * bendDerivative,
                along, normalX * lateralOffset - crossX, -normalZ * lateralOffset - crossZ);
    }

    static double mountainWidth(int contributors){return Mth.clamp(.9+.30*Math.sqrt(contributors),1.35,3.5);}
    private static double width(int contributors, boolean valleyRivers, boolean terrainSurvey, boolean broadMeanders) {
        if (broadMeanders) return Mth.clamp(1.20 + 0.53 * Math.sqrt(contributors), 1.8, 16.0);
        if (terrainSurvey) return Mth.clamp(1.05 + 0.96 * Math.sqrt(contributors), 2.0, 15.0);
        if (valleyRivers) return Mth.clamp(0.75 + 0.68 * Math.sqrt(contributors), 1.8, 13.0);
        return Mth.clamp(0.9 + 0.48 * Math.sqrt(contributors), 1.7, 8.5);
    }
}

