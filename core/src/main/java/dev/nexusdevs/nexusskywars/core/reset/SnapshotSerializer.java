package dev.nexusdevs.nexusskywars.core.reset;

import dev.nexusdevs.nexusskywars.core.model.BlockSnapshotChunk;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Serializes arena chunk snapshots with ZSTD (when available on the JVM) and
 * transparent GZIP fallback so zero external plugins or native crashes occur.
 */
public final class SnapshotSerializer {
    private static final int MAGIC = 0x4E535731; // "NSW1"
    private static final byte CODEC_GZIP = 1;
    private static final byte CODEC_ZSTD = 2;

    private SnapshotSerializer() {}

    public static void writeSnapshot(Path targetFile, List<BlockSnapshotChunk> chunks) throws IOException {
        Files.createDirectories(targetFile.getParent());
        ByteArrayOutputStream raw = new ByteArrayOutputStream(64 * 1024);
        try (DataOutputStream out = new DataOutputStream(raw)) {
            out.writeInt(chunks.size());
            for (BlockSnapshotChunk c : chunks) {
                out.writeInt(c.chunkX());
                out.writeInt(c.chunkZ());
                out.writeByte(c.minLocalX());
                out.writeByte(c.maxLocalX());
                out.writeInt(c.minY());
                out.writeInt(c.maxY());
                out.writeByte(c.minLocalZ());
                out.writeByte(c.maxLocalZ());

                out.writeInt(c.palette().size());
                for (String p : c.palette()) {
                    out.writeUTF(p);
                }

                out.writeInt(c.rlePaletteIndices().length);
                for (int i = 0; i < c.rlePaletteIndices().length; i++) {
                    out.writeInt(c.rlePaletteIndices()[i]);
                    out.writeInt(c.rleRunLengths()[i]);
                }

                out.writeInt(c.blockEntityHints().size());
                for (Map.Entry<Integer, String> entry : c.blockEntityHints().entrySet()) {
                    out.writeInt(entry.getKey());
                    out.writeUTF(entry.getValue());
                }
            }
        }

        byte[] payload = raw.toByteArray();
        byte codec = CODEC_GZIP;
        byte[] compressed = tryZstdCompress(payload);
        if (compressed != null) {
            codec = CODEC_ZSTD;
        } else {
            compressed = gzipCompress(payload);
        }

        Path tmp = targetFile.resolveSibling(targetFile.getFileName() + ".tmp");
        try (DataOutputStream fileOut = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            fileOut.writeInt(MAGIC);
            fileOut.writeByte(codec);
            fileOut.writeInt(payload.length);
            fileOut.writeInt(compressed.length);
            fileOut.write(compressed);
        }
        Files.move(tmp, targetFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    public static List<BlockSnapshotChunk> readSnapshot(Path sourceFile) throws IOException {
        byte codec;
        int uncompressedLen;
        byte[] compressed;
        try (DataInputStream fileIn = new DataInputStream(new BufferedInputStream(Files.newInputStream(sourceFile)))) {
            int magic = fileIn.readInt();
            if (magic != MAGIC) {
                throw new IOException("Invalid NexusSkywars snapshot header");
            }
            codec = fileIn.readByte();
            uncompressedLen = fileIn.readInt();
            int compressedLen = fileIn.readInt();
            compressed = fileIn.readNBytes(compressedLen);
        }

        byte[] payload = (codec == CODEC_ZSTD)
                ? tryZstdDecompress(compressed, uncompressedLen)
                : gzipDecompress(compressed);

        List<BlockSnapshotChunk> chunks = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload))) {
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                int cx = in.readInt();
                int cz = in.readInt();
                int minLx = in.readUnsignedByte();
                int maxLx = in.readUnsignedByte();
                int minY = in.readInt();
                int maxY = in.readInt();
                int minLz = in.readUnsignedByte();
                int maxLz = in.readUnsignedByte();

                int paletteSize = in.readInt();
                List<String> palette = new ArrayList<>(paletteSize);
                for (int p = 0; p < paletteSize; p++) {
                    palette.add(in.readUTF());
                }

                int runCount = in.readInt();
                int[] indices = new int[runCount];
                int[] lengths = new int[runCount];
                for (int r = 0; r < runCount; r++) {
                    indices[r] = in.readInt();
                    lengths[r] = in.readInt();
                }

                int beCount = in.readInt();
                Map<Integer, String> beHints = new HashMap<>(beCount);
                for (int b = 0; b < beCount; b++) {
                    beHints.put(in.readInt(), in.readUTF());
                }

                chunks.add(new BlockSnapshotChunk(cx, cz, minLx, maxLx, minY, maxY, minLz, maxLz,
                        palette, indices, lengths, beHints));
            }
        }
        return chunks;
    }

    private static byte[] tryZstdCompress(byte[] data) {
        try {
            Class<?> zstdClass = Class.forName("com.github.luben.zstd.Zstd");
            var method = zstdClass.getMethod("compress", byte[].class);
            return (byte[]) method.invoke(null, (Object) data);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static byte[] tryZstdDecompress(byte[] compressed, int uncompressedLen) throws IOException {
        try {
            Class<?> zstdClass = Class.forName("com.github.luben.zstd.Zstd");
            var method = zstdClass.getMethod("decompress", byte[].class, int.class);
            return (byte[]) method.invoke(null, compressed, uncompressedLen);
        } catch (Throwable ex) {
            throw new IOException("ZSTD runtime unavailable to decompress snapshot", ex);
        }
    }

    private static byte[] gzipCompress(byte[] data) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(out)) {
            gz.write(data);
        }
        return out.toByteArray();
    }

    private static byte[] gzipDecompress(byte[] compressed) throws IOException {
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
            return gz.readAllBytes();
        }
    }
}
