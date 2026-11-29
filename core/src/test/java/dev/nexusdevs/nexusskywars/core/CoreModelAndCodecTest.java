package dev.nexusdevs.nexusskywars.core;

import dev.nexusdevs.nexusskywars.core.model.ArenaBounds;
import dev.nexusdevs.nexusskywars.core.model.BlockSnapshotChunk;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.core.progression.LevelCalculator;
import dev.nexusdevs.nexusskywars.core.reset.RleBlockCodec;
import dev.nexusdevs.nexusskywars.core.reset.SnapshotSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CoreModelAndCodecTest {

    @Test
    void rleCodecCompressesRepeatedBlocks() {
        List<String> input = List.of(
                "minecraft:air", "minecraft:air", "minecraft:air",
                "minecraft:stone", "minecraft:stone",
                "minecraft:air"
        );
        RleBlockCodec.EncodedBlocks encoded = RleBlockCodec.encode(input);
        assertEquals(List.of("minecraft:air", "minecraft:stone"), encoded.palette());
        assertArrayEquals(new int[]{0, 1, 0}, encoded.indices());
        assertArrayEquals(new int[]{3, 2, 1}, encoded.lengths());
    }

    @Test
    void snapshotSerializerRoundTrips(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("test.nsw");
        BlockSnapshotChunk chunk = new BlockSnapshotChunk(
                1, -2, 0, 15, 64, 70, 0, 15,
                List.of("minecraft:air", "minecraft:oak_planks"),
                new int[]{0, 1},
                new int[]{100, 1692},
                Map.of(5, "chest")
        );
        SnapshotSerializer.writeSnapshot(file, List.of(chunk));
        List<BlockSnapshotChunk> read = SnapshotSerializer.readSnapshot(file);
        assertEquals(1, read.size());
        BlockSnapshotChunk out = read.getFirst();
        assertEquals(1, out.chunkX());
        assertEquals(-2, out.chunkZ());
        assertEquals(List.of("minecraft:air", "minecraft:oak_planks"), out.palette());
        assertArrayEquals(new int[]{0, 1}, out.rlePaletteIndices());
        assertArrayEquals(new int[]{100, 1692}, out.rleRunLengths());
        assertEquals("chest", out.blockEntityHints().get(5));
    }

    @Test
    void arenaBoundsNormalizesAndComputesColumns() {
        ArenaBounds bounds = new ArenaBounds("minecraft:overworld", 15, 100, 15, -1, 50, 0);
        assertEquals(-1, bounds.minX());
        assertEquals(15, bounds.maxX());
        assertEquals(50, bounds.minY());
        assertEquals(100, bounds.maxY());
        assertTrue(bounds.contains(0, 75, 8));
        assertFalse(bounds.contains(-2, 75, 8));
        assertEquals(2, bounds.chunkColumns().size());
    }

    @Test
    void profileAndLevelProgressionRespectCapsAndFloors() {
        assertEquals(1, LevelCalculator.levelForXp(0));
        assertEquals(11, LevelCalculator.levelForXp(10_000));
        assertEquals(12, LevelCalculator.levelForXp(20_000));

        PlayerProfile profile = new PlayerProfile(UUID.randomUUID(), "Tester");
        profile.addSouls(500);
        assertEquals(250, profile.getSouls());

        profile.setRankedRating(350);
        profile.applyRankedDelta(-100);
        assertEquals(300, profile.getRankedRating());
    }
}
