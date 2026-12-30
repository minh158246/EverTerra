package com.everterra.next.c9;

/** Conservative rejection of 64-block shell intervals. Never approximate a written block. */
final class TrunkBounds {
    static final int FIRST=-NineHeavens.STEP-192;
    static final int COUNT=(9*NineHeavens.STEP+102-FIRST)/64+1;
    private static final int BINS=512;
    private static final short[][] LIMITS=new short[BINS][COUNT*2];
    static {
        for(int bin=0;bin<BINS;bin++){
            double angle=(bin+.5)*Math.TAU/BINS-Math.PI;
            double lo=TreeScale.radius(FIRST,angle);
            for(int i=0;i<COUNT;i++){
                int y=FIRST+i*64;
                double hi=TreeScale.radius(y+64,angle);
                // |dr/dAngle| <= nominal*(.055*9+.028*17+.04*4+.09*6*3)+34.
                // Nominal including collar <= 510 below 1536, <=198 above.
                // At most PI/512 radians from bin centre. Both endpoints bound
                // every interpolated radius, including the 11-block inner wall.
                int margin=y<1536?10:4;
                LIMITS[bin][2*i]=(short)(Math.floor(Math.min(lo,hi))-margin-12);
                LIMITS[bin][2*i+1]=(short)(Math.ceil(Math.max(lo,hi))+margin);
                lo=hi;
            }
        }
    }
    static short[] limits(double angle){
        return LIMITS[Math.min(BINS-1,(int)((angle+Math.PI)*(BINS/Math.TAU)))];
    }
}
