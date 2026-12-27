package com.everterra.next.client;
/** Explicit independent hand/torso release poses for the two native transforming weapons.
 * Angles in radians: main pitch/yaw/roll, off pitch/yaw/roll, torso yaw/pitch.
 * Shared with optional PAL and native first-person fallback. */
final class AscendantPlayerGestures{
 private AscendantPlayerGestures(){}
 private static final float[][][] WIND={
  {{-1.7f,.55f,.35f,-1.1f,-.3f,-.2f,.25f,-.08f},{-2.0f,.12f,.3f,-1.9f,-.18f,-.3f,.03f,-.12f},{-1.2f,1.1f,.65f,-.9f,-.4f,-.2f,.48f,.12f},{-1.3f,.3f,.4f,-1.3f,-.3f,-.4f,.06f,-.05f},{-2.5f,.22f,.18f,-2.2f,-.2f,-.2f,.04f,-.2f},{-1.65f,-.5f,-.35f,-1.2f,.2f,.3f,-.22f,.02f},{-1.0f,.65f,.15f,-.7f,-.25f,-.2f,.4f,.22f},{-1.5f,1.15f,.65f,-.8f,-.25f,-.15f,.5f,.10f},{-1.1f,.62f,.4f,-1.5f,-.7f,-.35f,.15f,.03f},{-2.55f,.05f,.1f,-2.5f,-.05f,-.1f,0,-.28f}},
  {{-2.35f,.2f,.15f,-1.2f,-.4f,-.2f,.13f,-.18f},{-1.1f,.65f,.35f,-1.3f,-.5f,-.25f,.12f,.02f},{-1.4f,.6f,.3f,-1.4f,-.6f,-.3f,.08f,-.12f},{-1.8f,1.0f,.75f,-1.45f,-.15f,-.25f,.55f,-.06f},{-1.35f,-.95f,-.4f,-1.35f,.95f,.4f,-.15f,.1f},{-1.8f,.5f,.2f,-1.7f,-.55f,-.2f,.02f,-.15f},{-1.2f,1.05f,.4f,-1.8f,-.44f,-.5f,.35f,.04f},{-1.4f,.25f,.16f,-1.55f,-.25f,-.16f,0,-.07f},{-1.0f,.70f,.42f,-1.55f,-.31f,-.2f,.25f,.05f},{-1.9f,.85f,.5f,-.75f,-.9f,-.3f,.23f,-.08f},{-1.5f,1.05f,.7f,-1.5f,-1.05f,-.7f,0,-.13f},{-2.5f,1.05f,.2f,-2.5f,-1.05f,-.2f,0,-.22f}}
 };
 private static final float[][][] RELEASE={
  {{-1.25f,-.4f,-.35f,-.85f,-.15f,-.1f,-.25f,.22f},{-1.65f,.65f,.22f,-1.65f,-.65f,-.22f,0,.07f},{-1.45f,-1.1f,-.65f,-.75f,-.3f,-.1f,-.55f,.12f},{-1.0f,-.2f,.12f,-.85f,-.44f,-.25f,-.15f,.23f},{-.65f,-.48f,-.45f,-1.3f,-.6f,-.22f,-.45f,.4f},{-1.15f,.65f,.3f,-1.4f,-.44f,-.4f,.3f,-.04f},{-.9f,-.3f,-.12f,-1.05f,-.4f,-.25f,-.25f,.3f},{-1.3f,-1.2f,-.5f,-1.1f,-.2f,-.4f,-.6f,.1f},{-1.65f,-.45f,.35f,-1.55f,.55f,-.35f,-.18f,.02f},{-1.8f,.9f,.45f,-1.8f,-.9f,-.45f,0,.12f}},
  {{-1.35f,-.10f,-.12f,-.7f,-.4f,-.2f,-.1f,.07f},{-1.7f,.35f,.17f,-1.45f,-.7f,-.4f,-.1f,-.04f},{-1.85f,-.12f,0,-1.3f,-.12f,-.1f,-.14f,.2f},{-1.2f,-1.1f,-.65f,-1.25f,.2f,-.25f,-.55f,.35f},{-1.55f,1.1f,.6f,-1.55f,-1.1f,-.6f,0,.12f},{-1.6f,.95f,.35f,-1.6f,-.95f,-.35f,0,.05f},{-1.4f,-1.0f,-.5f,-1.0f,-.25f,-.2f,-.4f,.1f},{-1.65f,-.15f,.07f,-1.05f,-.35f,-.42f,-.16f,.21f},{-1.3f,-.7f,-.42f,-1.3f,.65f,.38f,-.35f,.13f},{-1.2f,-.3f,-.3f,-1.7f,-.35f,-.4f,-.12f,.14f},{-1.7f,.10f,.08f,-1.7f,-.10f,-.08f,0,.24f},{-1.5f,1.35f,.7f,-1.5f,-1.35f,-.7f,0,.24f}}
 };
 static float[] get(int kind,int mode,boolean release){return kind>=0&&kind<2&&mode>=0&&mode<WIND[kind].length?(release?RELEASE:WIND)[kind][mode]:null;}
}
