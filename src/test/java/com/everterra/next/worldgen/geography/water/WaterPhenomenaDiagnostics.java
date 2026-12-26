package com.everterra.next.worldgen.geography.water;

import com.everterra.next.ecology.coastal.CoastalEcology;
import com.everterra.next.ecology.coastal.CoastalTides;
import com.everterra.next.ecology.coastal.EstuarySediment;
import com.everterra.next.worldgen.geography.hydrology.RiverRapids;
import com.everterra.next.worldgen.geography.hydrology.RiverRunoff;

public final class WaterPhenomenaDiagnostics {
    private WaterPhenomenaDiagnostics() {}

    public static void main(String[] args) {
        checkWindAndWaves();
        checkSwellPackets();
        checkMarineDynamics();
        checkWaveRefraction();
        checkWaveDrift();
        checkRiverRunoff();
        checkRapids();
        checkLakeLayers();
        checkLakeSeiche();
        checkTides();
        checkSedimentPlume();
        checkSurfCurrents();
        checkStormSurge();
    }

    private static void checkMarineDynamics(){
        long salt=MarineDynamics.salt(2840588629480085028L);
        int dry=0,wet=0,storms=0;double peak=0;double low=10,high=-10;
        MarineDynamics.Storm sample=null;double sx=0,sz=0,st=0;
        for(int x=-2200;x<2400;x+=113)for(int z=-1700;z<1800;z+=137)for(int t=0;t<30000;t+=251){
            var w=MarineDynamics.storm(salt,x,z,t);
            if(w.rain()<.01)dry++;else wet++;
            if(w.thunder()>.2)storms++;
            if(w.strength()>peak){peak=w.strength();sample=w;sx=x;sz=z;st=t;}
        }
        require(dry>10000&&wet>100&&storms>5&&peak>.6,"locally varying seeded storm lifecycle");
        require(sample.equals(MarineDynamics.storm(salt,sx,sz,st)),"storm reproducible after unloaded time");
        var nearby=MarineDynamics.storm(salt,sx+0.001,sz,st);
        require(Math.abs(nearby.rain()-sample.rain())<.001,"storm spatial continuity");
        for(int t=0;t<24000;t+=20){var a=MarineDynamics.tide(salt,400,-630,t);low=Math.min(low,a.height());high=Math.max(high,a.height());}
        require(low<-.55&&high>.55,"signed tidal rise and exposure");
        require(MarineDynamics.runup(.7,3,1)>MarineDynamics.runup(.7,3,6),"shore wave runup attenuates inland");
        require(MarineDynamics.runup(.7,0,1)<MarineDynamics.runup(.7,3,1),"crest advance and retreat");
        var surface=MarineDynamics.layer(salt,-163,-3742,0,64,.12,.04,.03);
        var mid=MarineDynamics.layer(salt,-163,-3742,24,64,.12,.04,.03);
        var bottom=MarineDynamics.layer(salt,-163,-3742,61,64,.12,.04,.03);
        require(surface.vx()>0&&bottom.vx()<0&&bottom.temperature()<mid.temperature()&&mid.temperature()<surface.temperature(),
                "stratified temperature and return circulation");
        double up=0,down=0;for(int i=-900;i<900;i+=19)for(int j=-900;j<900;j+=43){double v=MarineDynamics.vertical(salt,i,j,30,64);up=Math.max(up,v);down=Math.min(down,v);}
        require(up>.01&&down<-.01,"vertical upwelling and downwelling regions");
        System.out.printf(java.util.Locale.ROOT,"PASS regional storm wet %d dry %d thunder %d peak %.3f; tide %.3f..%.3f; up/down %.4f %.4f%n",
            wet,dry,storms,peak,low,high,up,down);
    }

    private static void checkSwellPackets(){
        var calm=new SwellField.Node(0.25,0.075,false);
        var storm=new SwellField.Node(0.25,0.27,false);
        double peak=0,rainPeak=0,rough=0,calmTotal=0,stormTotal=0;
        int quiet=0,stormQuiet=0,small=0,large=0;
        for(int site=0;site<60;site++)for(int t=0;t<1600;t+=4){
            double x=400+site*151.7,z=-630+site*83.3;
            double a=SwellField.height((i,j)->calm,x,z,t,0,0);
            double b=SwellField.height((i,j)->storm,x,z,t,1,1);
            double rain=SwellField.height((i,j)->storm,x,z,t,1,0);
            require(Double.isFinite(a)&&Double.isFinite(b)&&a>=0&&b>=0,"finite wave energy");
            calmTotal+=a;stormTotal+=b;
            if(a<0.005)quiet++;
            if(b<0.02)stormQuiet++;
            if(b>0.02&&b<0.4)small++;
            if(b>3)large++;
            peak=Math.max(peak,a);rainPeak=Math.max(rainPeak,rain);rough=Math.max(rough,b);
        }
        require(quiet>1000&&stormQuiet>1000&&small>100&&large>5&&stormTotal>calmTotal*2,
            "weather shifts the distribution without prescribing wave heights");
        require(peak>0.65&&rough>3.2,"rare large crests in clear weather and storms");
        require(Math.abs(SwellField.height((x,z)->calm,12-1e-6,9,32,1,1)-SwellField.height((x,z)->calm,12+1e-6,9,32,1,1))<1e-5,
                "continuous across sample tile seam");
        require(SwellField.height((x,z)->null,400,-630,124,1,1)==0,"no wave on missing water samples");
        System.out.printf(java.util.Locale.ROOT,"PASS stochastic swell peaks calm %.3f rain %.3f storm %.3f quiet %d/%d storm quiet %d low %d large %d%n",
                peak,rainPeak,rough,quiet,24000,stormQuiet,small,large);
    }

    private static void checkWindAndWaves() {
        var dry = SurfaceWaves.wind(42, 500, -700, 6000, 0, 0);
        var storm = SurfaceWaves.wind(42, 500, -700, 6000, 1, 1);
        var across = SurfaceWaves.wind(42, 501, -700, 6001, 0, 0);
        require(storm.strength() > dry.strength(), "storms strengthen the same regional wind");
        require(Math.hypot(dry.dx() - across.dx(), dry.dz() - across.dz()) < 0.002,
                "wind direction moves smoothly through space and time");

        var east = new SurfaceWaves.Wind(1, 0, 0.86);
        int exposed = SurfaceWaves.fetch(east, (x, z) -> true);
        int sheltered = SurfaceWaves.fetch(east, (x, z) -> x > -18);
        require(exposed == 96 && sheltered == 17, "upwind land cuts fetch");
        require(SurfaceWaves.fetch(east, (x, z) -> x > 0) == 0, "dry upwind bank is sheltered");
        var open = SurfaceWaves.sample(east, exposed, 8);
        var bay = SurfaceWaves.sample(east, sheltered, 8);
        var shallow = SurfaceWaves.sample(east, exposed, 2);
        require(open.amplitude() > bay.amplitude() && open.wavelength() > bay.wavelength(),
                "waves build across uninterrupted water");
        require(!open.breaking() && shallow.breaking() && shallow.amplitude() > open.amplitude(),
                "the same swell steepens and breaks in shallow water");
        require(SurfaceWaves.sample(dry, exposed, 8).amplitude() < SurfaceWaves.sample(storm, exposed, 8).amplitude(),
                "storm waves grow above the calm sea");
        double oldPhase = SurfaceWaves.phase(1, 0, 50, 1, 0, open.wavelength(), open.speed());
        double movingPhase = SurfaceWaves.phase(1 + open.speed(), 0, 51, 1, 0, open.wavelength(), open.speed());
        require(Math.abs(oldPhase - movingPhase) < 1e-9, "crests travel with the prevailing wind");
        System.out.println("PASS wind continuity, fetch, wind-driven wave travel and shallow breaking");
    }

    private static void checkWaveRefraction() {
        var wind = new SurfaceWaves.Wind(-0.60, 0.80, 0.90);
        var wave = SurfaceWaves.sample(wind, 82, 2);
        var shallow = WaveRefraction.approach(wind, wave, 2, 2, 9, 5, 5);
        var deep = WaveRefraction.approach(wind, wave, 8, 2, 9, 5, 5);
        require(shallow.dx() < wind.dx() && shallow.dz() > 0 && shallow.dz() < wind.dz(),
                "an oblique swell turns towards the shallow side of an east-facing shelf");
        require(shallow.wave().speed() < wave.speed() && shallow.wave().wavelength() < wave.wavelength()
                && Math.abs(shallow.wave().speed() / shallow.wave().wavelength() - wave.speed() / wave.wavelength()) < 1e-9,
                "shoaling slows wave travel and shortens crests while preserving their period");
        require(deep.wave().equals(wave) && deep.dx() == wind.dx() && deep.dz() == wind.dz(),
                "deep-water direction is unaffected");
        var offshore = WaveRefraction.approach(new SurfaceWaves.Wind(0.60, 0.80, 0.90), wave, 2, 2, 9, 5, 5);
        var incomplete = WaveRefraction.approach(wind, wave, 2, -1, 9, 5, 5);
        require(offshore.dx() > 0 && incomplete.dx() == wind.dx() && incomplete.dz() == wind.dz(),
                "offshore waves and unloaded bathymetry never create a false coastal turn");
        System.out.println("PASS shoreward wave refraction, shoaling and retained wave period");
    }

    private static void checkWaveDrift() {
        var storm = new WaveRefraction.Travel(0.6, -0.8, new SurfaceWaves.Wave(0.29, 7, 0.29, false));
        var top = WaveDrift.sample(storm, 0);
        var below = WaveDrift.sample(storm, 1);
        var clear = new WaveRefraction.Travel(0.6, -0.8, new SurfaceWaves.Wave(0.018, 5, 0.20, false));
        var breaking = new WaveRefraction.Travel(0.6, -0.8, new SurfaceWaves.Wave(0.21, 4, 0.17, true));
        require(top.speed() > 0.015 && top.vx() > 0 && top.vz() < 0,
                "storm waves carry surface water in their direction of propagation");
        require(below.speed() < top.speed() * 0.25 && WaveDrift.sample(storm, 3).speed() == 0,
                "wave drift falls off quickly below the surface");
        require(WaveDrift.sample(clear, 0).speed() == 0 && WaveDrift.sample(breaking, 0).speed() == 0,
                "calm water adds negligible drift and surf transport is handled by the surf model");
        System.out.println("PASS directional wave transport, depth attenuation and separate breaking waves");
    }

    private static void checkRiverRunoff() {
        var rest = RiverRunoff.CLEAR;
        require(RiverRunoff.advance(rest, 0, 20).equals(rest), "clear weather leaves base flow intact");
        var pulse = rest;
        for (int ticks = 0; ticks < 160; ticks += 20) pulse = RiverRunoff.advance(pulse, 1, 20);
        require(pulse.speedMultiplier() > 1.4 && pulse.sediment() > 0.45, "rain mobilizes runoff and sediment");
        var longStorm = pulse;
        for (int ticks = 0; ticks < 900; ticks += 20) longStorm = RiverRunoff.advance(longStorm, 1, 20);
        require(longStorm.runoff() > pulse.runoff() && longStorm.sediment() < pulse.sediment(),
                "first flush can muddy the river before the flow peaks");
        var falling = RiverRunoff.advance(longStorm, 0, 200);
        require(falling.runoff() > 0.50 && falling.runoff() < longStorm.runoff(),
                "the river drains gradually after rainfall ends");
        var recovered = RiverRunoff.advance(falling, 0, 5000);
        require(recovered.speedMultiplier() < 1.005 && recovered.sediment() < 0.005,
                "water clears and approaches base flow after recession");
        System.out.println("PASS river runoff rise, first-flush sediment and recession");
    }

    private static void checkRapids() {
        double clear = RiverRapids.strength(1, 5, 0.085);
        double storm = RiverRapids.strength(1, 5, 0.14);
        require(clear > 0.4 && storm > clear && storm <= 1,
                "whitewater strengthens on a fast shallow sill as runoff increases");
        require(RiverRapids.strength(1, 1, 0.14) == 0 && RiverRapids.strength(1, 5, 0.03) == 0,
                "uniform depths and slow water do not produce whitewater");
        require(RiverRapids.strength(5, 1, 0.14) == 0 && RiverRapids.strength(0, 5, 0.14) == 0,
                "reversed and disconnected profiles do not form a hydraulic jump");
        System.out.println("PASS whitewater over shallow sills, storm response and flat-water control");
    }

    private static void checkLakeLayers() {
        var summer = LakeLayers.column(0.75, 1, 0.15, 0.75, 20, false);
        require(summer.regime() == LakeLayers.Regime.STRATIFIED, "a deep lake forms warm upper and cold lower water");
        require(summer.at(0).temperatureCelsius() - summer.at(20).temperatureCelsius() > 10,
                "summer surface is substantially warmer than the lake bed");
        require(summer.at(0).oxygenMgPerL() - summer.at(20).oxygenMgPerL() > 3,
                "stratification can lower deep-water oxygen");
        var spring = LakeLayers.column(0.75, -1, 0.5, 0.75, 20, false);
        require(spring.regime() == LakeLayers.Regime.MIXED && spring.at(0).equals(spring.at(20))
                && spring.at(20).oxygenMgPerL() > summer.at(20).oxygenMgPerL(),
                "turnover mixes temperature and restores deep oxygen");
        var sheltered = LakeLayers.column(0.75, 1, 0.1, 0.3, 8, false);
        var wind = LakeLayers.column(0.75, 1, 0.9, 0.3, 8, false);
        require(sheltered.regime() == LakeLayers.Regime.STRATIFIED && wind.regime() == LakeLayers.Regime.MIXED,
                "strong wind mixes a shallower lake");
        var frozen = LakeLayers.column(0.10, -1, 0.9, 0.60, 12, true);
        require(frozen.regime() == LakeLayers.Regime.ICE_COVERED
                && frozen.at(0).temperatureCelsius() < frozen.at(12).temperatureCelsius(),
                "under ice the lake has an inverse temperature gradient");
        System.out.println("PASS lake summer layers, mixed seasons, wind mixing and inverse layers under ice");
    }

    private static void checkLakeSeiche() {
        var east = LakeSeiche.sample(66, 6, 1, 0.9, 0);
        var west = LakeSeiche.sample(66, 6, 0, 0.9, 0);
        int period = east.period();
        var returnFlow = LakeSeiche.sample(66, 6, 0.5, 0.9, period / 4);
        var rebound = LakeSeiche.sample(66, 6, 0.5, 0.9, period * 3L / 4);
        require(east.height() > 0.20 && west.height() < -0.20,
                "initial tilt has opposing levels at the two banks");
        require(LakeSeiche.sample(66, 6, 1, 0.9, period / 2).height() < -0.15
                && returnFlow.current() < -0.055 && rebound.current() > 0.035,
                "rebounds reverse water level at the bank and flow through the middle");
        require(Math.abs(LakeSeiche.sample(66, 6, 1, 0.9, period / 4).current()) < 1e-10
                && LakeSeiche.sample(66, 6, 1, 0.9, period).height() < east.height() * 0.6,
                "flow stops at the end wall and the next crest loses energy");
        require(LakeSeiche.sample(16, 6, 1, 0.9, 0).period() == 0
                && LakeSeiche.sample(66, 6, 1, 0.9, period * 7L).period() == 0,
                "small pools and fully settled basins have no standing oscillation");
        System.out.println("PASS basin-wide lake seiche, opposite banks, current reversal and damping");
    }

    private static void checkTides() {
        var mouth = CoastalEcology.sample((x, z) -> {
            if (z != 0) return CoastalEcology.Cell.LAND;
            if (x <= -5) return CoastalEcology.Cell.OCEAN;
            if (x >= 5) return CoastalEcology.Cell.RIVER;
            return CoastalEcology.Cell.WATER;
        }, 0.5);
        var rising = CoastalTides.current(mouth, CoastalTides.phase(0));
        var falling = CoastalTides.current(mouth, CoastalTides.phase(CoastalTides.PERIOD / 2L));
        require(rising.vx() > 0.05 && falling.vx() < -0.05,
                "flood tide follows the estuary inland and ebb tide reverses it");
        require(CoastalTides.current(mouth, CoastalTides.phase(CoastalTides.PERIOD / 4L)).speed() == 0
                && CoastalTides.current(mouth, CoastalTides.phase(CoastalTides.PERIOD * 3L / 4)).speed() == 0,
                "high and low tide have slack water");
        var inland = CoastalEcology.sample((x, z) -> CoastalEcology.Cell.WATER, 0.5);
        require(CoastalTides.current(inland, CoastalTides.phase(0)).speed() == 0,
                "disconnected inland water has no estuarine tide");
        require(CoastalTides.phase(1_000).equals(CoastalTides.phase(CoastalTides.PERIOD + 1_000)),
                "surface level and tidal current repeat together");
        System.out.println("PASS estuary flood tide, ebb tide, slack water and isolation from inland water");
    }

    private static void checkSedimentPlume() {
        var storm = RiverRunoff.CLEAR;
        for (int age = 0; age < 200; age += 20) storm = RiverRunoff.advance(storm, 1, 20);
        var ebb = CoastalTides.phase(CoastalTides.PERIOD / 2);
        var flood = CoastalTides.phase(0);
        var near = CoastalEcology.sample((x, z) -> x < -5 ? CoastalEcology.Cell.RIVER : CoastalEcology.Cell.OCEAN, ebb.height());
        var far = CoastalEcology.sample((x, z) -> x < -16 ? CoastalEcology.Cell.RIVER : CoastalEcology.Cell.OCEAN, ebb.height());
        var blocked = CoastalEcology.sample((x, z) -> x < -5 ? CoastalEcology.Cell.RIVER
                : x == -5 ? CoastalEcology.Cell.LAND : CoastalEcology.Cell.OCEAN, ebb.height());
        double outflow = EstuarySediment.concentration(near, storm, 0, ebb);
        double clearerWater = EstuarySediment.concentration(near, RiverRunoff.CLEAR, 0, ebb);
        double incoming = EstuarySediment.concentration(near, storm, 0, flood);
        require(outflow > 0.3 && outflow > 4 * clearerWater && outflow > incoming,
                "river runoff and ebb tide export more suspended sediment");
        require(EstuarySediment.concentration(far, storm, 0, ebb) < outflow * 0.55,
                "mixing with seawater dilutes the plume away from the river");
        require(EstuarySediment.concentration(blocked, storm, 0, ebb) == 0,
                "a dry barrier prevents the plume crossing into the sea");
        System.out.println("PASS connected estuary sediment plume, stronger ebb export and offshore dilution");
    }

    private static void checkSurfCurrents() {
        var wind = new SurfaceWaves.Wind(-0.80, 0.60, 0.94);
        SurfCurrents.DepthField open = (x, z) -> x < -5 ? 0 : x > 5 ? 10 : 5;
        var along = SurfCurrents.sample(open, wind, 0.26);
        require(along.vz() > 0.025 && along.vx() == 0 && along.ripSpeed() == 0,
                "oblique breaking waves drive water along the shoreline");
        SurfCurrents.DepthField channel = (x, z) -> x < -5 ? 0 : x > 5 ? 10 : Math.abs(z) <= 2 ? 5 : 2;
        var rip = SurfCurrents.sample(channel, wind, 0.26);
        require(rip.ripSpeed() > 0.05 && rip.vx() > 0.05 && rip.vz() > 0,
                "a break between sandy shoulders defines an offshore jet");
        require(SurfCurrents.sample(channel, wind, 0.03).speed() == 0,
                "weak waves do not drive strong surf currents");
        require(SurfCurrents.sample(channel, new SurfaceWaves.Wind(1, 0, 0.94), 0.26).speed() == 0,
                "offshore wind does not pretend to be shoreward surf");
        require(SurfCurrents.sample((x, z) -> x > 3 ? -1 : 5, wind, 0.26).speed() == 0,
                "unloaded columns do not create false shorelines");
        System.out.println("PASS longshore drift, sandbar rip current, calm and unloaded coasts");
    }

    private static void checkStormSurge() {
        var onshore = new SurfaceWaves.Wind(-0.94, 0.34, 0.93);
        var offshore = new SurfaceWaves.Wind(0.94, 0.34, 0.93);
        SurfCurrents.DepthField shelf = (x, z) -> x < -5 ? 0 : x > 5 ? 6 : 2;
        SurfCurrents.DepthField steep = (x, z) -> x < -5 ? 0 : x > 5 ? 12 : 7;
        var clear = CoastalStormSurge.CLEAR;
        var coast = SurfCurrents.shore(shelf, onshore);
        require(CoastalStormSurge.sample(clear, coast, 96).height() == 0, "clear conditions add no storm level");
        var storm = clear;
        for (int elapsed = 0; elapsed < 240; elapsed += 20) storm = CoastalStormSurge.advance(storm, 1, 20);
        var surge = CoastalStormSurge.sample(storm, coast, 96);
        require(surge.height() > 0.38 && surge.vx() < -0.01, "sustained storm wind piles water onto the shelf");
        require(CoastalStormSurge.sample(storm, SurfCurrents.shore(steep, onshore), 96).height() < surge.height() * 0.6
                && CoastalStormSurge.sample(storm, SurfCurrents.shore(shelf, offshore), 96).height() == 0
                && CoastalStormSurge.sample(storm, coast, 7).height() == 0, "depth, shoreward wind and fetch gate surge");
        var recession = CoastalStormSurge.sample(CoastalStormSurge.advance(storm, 0, 180), coast, 96);
        require(recession.height() > 0.20 && recession.height() < surge.height() && recession.vx() > 0,
                "surge drains gradually and the extra flow reverses offshore after the storm");
        System.out.println("PASS wind-driven storm surge, shallow shelf exposure and recession");
    }

    private static void require(boolean condition, String problem) {
        if (!condition) throw new IllegalStateException(problem);
    }
}
