package com.everterra.next.worldgen.geography.hydrology;

/** A finite raster. Coordinates describe the sample at each cell's center. */
public record HydrologyRegion(int originX, int originZ, int width, int height, int stepBlocks) {
    public HydrologyRegion {
        if (width < 1 || height < 1 || stepBlocks < 1 || (long) width * height > 1_000_000) {
            throw new IllegalArgumentException("Invalid region dimensions or sampling step");
        }
        Math.toIntExact(originX + (width - 1L) * stepBlocks);
        Math.toIntExact(originZ + (height - 1L) * stepBlocks);
    }

    public int cellCount() {
        return width * height;
    }

    public int blockX(int index) {
        return (int) (originX + index % width * (long) stepBlocks);
    }

    public int blockZ(int index) {
        return (int) (originZ + index / width * (long) stepBlocks);
    }

    public int index(int column, int row) {
        if (column < 0 || column >= width || row < 0 || row >= height) {
            throw new IndexOutOfBoundsException("Cell outside hydrology region");
        }
        return row * width + column;
    }

    boolean onEdge(int index) {
        int column = index % width;
        int row = index / width;
        return column == 0 || row == 0 || column == width - 1 || row == height - 1;
    }
}