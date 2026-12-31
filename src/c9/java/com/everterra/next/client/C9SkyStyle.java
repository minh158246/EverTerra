package com.everterra.next.client;

/**
 * Client-only realm art direction. All bodies use the vanilla celestial atlas, pose
 * stack, depth and GPU buffers: no texture packs, shaders, loaded chunks or particles.
 * Colors are RGB; angle bases correspond to local visual solar/moon phase, not world time.
 */
public final class C9SkyStyle {
    public enum Anchor { SUN, MOON, FIXED }
    /** phase -1 uses the native moon phase; 0..7 refer to the native moon atlas. */
    public record Body(boolean moon, Anchor anchor, float azimuth, float angle,
                       float roll, float size, float opacity, int tint, int phase) {}
    public record Style(String name, int sky, int fog, int ambient, int sunset,
                        float blend, float glow, float skyFloor, float skyDayGain,
                        float fogBlend, float fogClear, float fogStorm, float fogStart,
                        float starFloor, float starGain, int starTint, float starAzimuth,
                        float starTilt, Body... bodies) {}

    private static Body sun(Anchor a,float az,float x,float roll,float scale,float alpha,int tint) {
        return new Body(false,a,az,x,roll,scale,alpha,tint,-1);
    }
    private static Body moon(Anchor a,float az,float x,float roll,float scale,float alpha,int tint,int phase) {
        return new Body(true,a,az,x,roll,scale,alpha,tint,phase);
    }
    private static final Style[] STYLES={
        // 0: charcoal ember-night; dim copper new moon and small scorched crescent.
        new Style("Ember Canopy",0x692318,0x512219,0xd39a77,0xb94b20,
            .92f,.36f,.68f,.18f, .81f,435,205,.73f, .025f,.15f,0xff9871,23,18,
            moon(Anchor.MOON,0,35,8,1.35f,.78f,0xff8055,3),
            moon(Anchor.FIXED,118,48,-12,.48f,.48f,0xffae79,5)),
        // 1: river of souls, a large silver-jade moon with a faint wandering companion.
        new Style("Soul Lantern",0x143d47,0x16323d,0x92cdd0,0x654a82,
            .90f,.32f,.64f,.23f, .76f,440,225,.75f, .12f,.31f,0x8fd4da,-37,26,
            moon(Anchor.MOON,0,48,0,1.62f,.90f,0xb7f9e6,0),
            moon(Anchor.FIXED,-106,36,18,.44f,.40f,0x7bc7d7,7)),
        // 2: familiar blue horizon; ordinary sun and waxing/waning moon.
        new Style("Mortal Day",0x81c0ef,0xb5cfcb,0xe2ecd3,0xffb967,
            .61f,.43f,.63f,.37f, .10f,36000,540,.93f, 0,.74f,0xe3eaff,0,0,
            sun(Anchor.SUN,0,0,0,1f,.96f,0xfff1c6),
            moon(Anchor.MOON,0,0,0,1f,.82f,0xf5f8ff,-1)),
        // 3: Taixu is a violet star ocean with visibly separate binary moons.
        new Style("Twin Void Moons",0x28174d,0x33234e,0xba9dea,0xb352bb,
            .96f,.15f,.77f,.13f, .81f,480,260,.78f, .12f,.93f,0xd9cbff,63,-28,
            moon(Anchor.MOON,-24,-12,-12,1.26f,.96f,0xc7c6ff,0),
            moon(Anchor.MOON,45,33,24,.69f,.88f,0xb38dff,5)),
        // 4: thin mountain air, small white solar core/halo and a frosty crescent.
        new Style("Glacial Dawn",0xb8d9f6,0xc5dae4,0xd8efff,0xd9b4eb,
            .76f,.45f,.65f,.35f, .43f,950,370,.87f, .026f,.40f,0xb8deff,8,37,
            sun(Anchor.SUN,0,0,0,1.32f,.20f,0xb2e3ff),
            sun(Anchor.SUN,0,0,0,.65f,.98f,0xfff6de),
            moon(Anchor.FIXED,-82,-55,10,.72f,.50f,0xd2f0ff,5)),
        // 5: turquoise island daylight, warm sun with a white-tide moon opposite the sea.
        new Style("Silver Tide",0x3da9bc,0x77c8ca,0xbde9dd,0xffaf78,
            .70f,.43f,.67f,.33f, .22f,1400,440,.91f, .015f,.48f,0xc5f4ee,91,11,
            sun(Anchor.SUN,-6,0,0,1.15f,.91f,0xffe5b2),
            moon(Anchor.FIXED,95,62,-18,1.13f,.56f,0xd8ffff,6)),
        // 6: bright gold court, massive layered square solar nimbus, no moon.
        new Style("Olympian Radiance",0xf4d59d,0xd8d6b8,0xffe5b7,0xffbf4a,
            .76f,.54f,.82f,.18f, .10f,36000,560,.94f, 0,.10f,0xffdf8a,-16,-8,
            sun(Anchor.SUN,0,0,0,1.82f,.18f,0xffc54c),
            sun(Anchor.SUN,0,0,0,1.22f,.98f,0xffdd81)),
        // 7: Shanhai dust and ochre sunset; squat red sun and an amber quarter moon.
        new Style("Beastland Dusk",0xc67346,0x997147,0xd9bd89,0xff6d36,
            .78f,.51f,.64f,.32f, .37f,700,310,.84f, .06f,.42f,0xffb474,18,-41,
            sun(Anchor.SUN,0,-8,0,1.38f,.89f,0xff8a4d),
            moon(Anchor.FIXED,-87,39,-15,.56f,.58f,0xf8cf9a,2)),
        // 8: spirit forest, luminous peach dawn and a prominent blossom-moon.
        new Style("Blossom Moon",0xeca5c7,0xcbb6cc,0xeae4d3,0xffd2ad,
            .78f,.44f,.69f,.30f, .33f,850,370,.86f, .045f,.50f,0xffc8f3,-43,-20,
            sun(Anchor.SUN,0,0,0,.83f,.77f,0xffead2),
            moon(Anchor.FIXED,89,-28,-22,1.38f,.78f,0xffd6e8,5)),
        // 9: deep-blue crown; a central gold moon and two asymmetric icy satellites.
        new Style("Crown of Stars",0x142250,0x263b65,0xc1c7ff,0x9b70df,
            .95f,.18f,.78f,.18f, .44f,1000,390,.88f, .18f,.89f,0xdacbff,112,47,
            moon(Anchor.MOON,0,12,0,1.48f,.98f,0xffe8ae,0),
            moon(Anchor.MOON,-52,24,-18,.52f,.85f,0xa5d7ff,6),
            moon(Anchor.FIXED,110,55,18,.35f,.70f,0xc7aaff,1))
    };
    /** Native twelve-block cloud cells, with a realm-specific silhouette phase and vertical layer.
     * Range is a cap, not a forced extra render distance; user Off/Fast/Fancy remains respected.
     */
    public record Cloud(int heightAboveCenter,int tint,float alpha,int rangeChunks,int driftTicks) {}
    private static final Cloud[] CLOUDS={
        new Cloud(91,0x8a4736,.86f,12,11370),       // ember canopy
        new Cloud(83,0x668c94,.76f,12,22500),      // spectral shroud
        new Cloud(144,0xf7f6ed,.75f,16,0),        // familiar fair-weather clouds
        new Cloud(118,0x74618e,.56f,10,5600),      // void banks
        new Cloud(76,0xe8f4fc,.93f,16,39400),     // low mountain clouds
        new Cloud(113,0xe0f8f2,.70f,14,72900),    // sea breeze
        new Cloud(174,0xfff9df,.72f,18,15100),    // high golden-edged clouds
        new Cloud(100,0xc1a47b,.66f,12,48300),    // dusty beastlands
        new Cloud(132,0xffe1eb,.68f,13,87200),    // blossom banks
        new Cloud(464,0xb1c7ee,.54f,15,60500)     // crown cloud cap above upper tree
    };
    private C9SkyStyle() {}
    public static Style of(int id){return STYLES[id];}
    public static Cloud cloud(int id){return CLOUDS[id];}
    /** Partition the sky at the midpoint between strata, not just inside the 384-block soil
     * band. The ordinary Overworld still owns the Y=0 band. No dependence on horizontal distance.
     * This means flying to an altitude above a mountain will not reveal a foreign realm.
     */
    public static int realmAt(double logicalY){
        if(logicalY< -768)return 0;
        int id=(int)Math.floor((logicalY+768)/1536.0);
        return id<1?-1:Math.min(id,9);
    }
    public static boolean sectionVisible(double logicalCameraY,double logicalSectionCenterY){
        return realmAt(logicalCameraY)==realmAt(logicalSectionCenterY);
    }
    public static int center(int id){return id==0?-1536:id*1536;}
    public static int cloudHeight(int id,int offset){
        return Math.min(14384,center(id)+offset+cloud(id).heightAboveCenter());
    }
    public static int cloudColor(int id,float daylight,float intensity){
        var c=cloud(id);float light=(.67f+.33f*clamp(daylight))*(1-.27f*clamp(intensity));
        int color=c.tint();
        int r=Math.round(((color>>16)&255)*light),g=Math.round(((color>>8)&255)*light),b=Math.round((color&255)*light);
        int a=Math.round(255f*clamp(c.alpha()+.09f*clamp(intensity)));
        return a<<24|r<<16|g<<8|b;
    }
    /** Clear realms use the normal renderer range in fair weather; storm fog still applies. */
    public static boolean clearAir(int id){return id==2||id==6;}
    public static float angle(Body b,float sunAngle,float moonAngle) {
        return (b.anchor()==Anchor.SUN?sunAngle:b.anchor()==Anchor.MOON?moonAngle:0f)
            +(float)Math.toRadians(b.angle());
    }
    public static float visibility(float intensity,Style style) {
        return style.fogClear()+(style.fogStorm()-style.fogClear())*clamp(intensity);
    }
    public static float stars(float daylight,float intensity,Style style) {
        return clamp(style.starFloor()+(1-clamp(daylight))*style.starGain())*(1-.38f*clamp(intensity));
    }
    public static float clamp(float v){return Math.max(0,Math.min(1,v));}
}
