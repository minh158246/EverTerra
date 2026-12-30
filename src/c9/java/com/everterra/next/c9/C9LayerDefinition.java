package com.everterra.next.c9;

// Inclusive block boundaries. The origin belongs to the world, never to the client.
public record C9LayerDefinition(int layerId, String displayName, int logicalCenterDepth,
    int actualCenterY,int thickness,int lowerBoundaryY,int upperBoundaryY, Profile rule) {
    public record Profile(String realmTheme, int eastWestRatio, String biomeSet, String mobSet,
            String weatherProfile,double gravityProfile,String fogProfile,String musicProfile,
            String bossProfile,int requiredUnlock,String surface,String rock,String foliage,
            int temperature,String fluid,double damage,int light,int structureSpacing,String time) {}
    public boolean contains(int y){return y>=lowerBoundaryY && y<=upperBoundaryY;}
}
