package com.everterra.next.client;

/** Model coordinates are uniformly compressed about the eye to fit the far plane.
 * Keep cutoffs in the same units, including the envelope of the represented object. */
public record HorizonProjection(double scale, double loaded) {
    public static HorizonProjection of(double axisDistance, double loaded) {
        return new HorizonProjection(loaded * .92 / (axisDistance + 200), loaded);
    }

    // Compress depth independently from angular projection. Real nearby blocks must
    // always occlude the remote tree, rather than being intersected by its proxy.
    public double skyDepth(double projectedLength,double farPlane) {
        double distance = Math.max(0, projectedLength / scale);
        return farPlane * (.84 + .12 * distance / (distance + loaded * 4));
    }
    public boolean distant(double projectedDistance, double worldRadius) {
        return projectedDistance > (loaded + worldRadius) * scale;
    }
}
