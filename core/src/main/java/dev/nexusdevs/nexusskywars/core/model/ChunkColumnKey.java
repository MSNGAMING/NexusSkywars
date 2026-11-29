package dev.nexusdevs.nexusskywars.core.model;

public record ChunkColumnKey(int chunkX, int chunkZ) {
    public long pack() {
        return (((long) chunkX) << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    public static ChunkColumnKey unpack(long packed) {
        return new ChunkColumnKey((int) (packed >> 32), (int) packed);
    }
}
