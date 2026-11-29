package dev.nexusdevs.nexusskywars.core.reset;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Encodes and decodes ordered BlockData strings using a local palette + RLE stream.
 */
public final class RleBlockCodec {

    private RleBlockCodec() {}

    public record EncodedBlocks(List<String> palette, int[] indices, int[] lengths) {}

    public static EncodedBlocks encode(List<String> blockDataOrder) {
        Map<String, Integer> paletteMap = new HashMap<>();
        List<String> palette = new ArrayList<>();
        List<Integer> runIndices = new ArrayList<>();
        List<Integer> runLengths = new ArrayList<>();

        int currentIdx = -1;
        int currentLen = 0;

        for (String data : blockDataOrder) {
            int idx = paletteMap.computeIfAbsent(data, k -> {
                int next = palette.size();
                palette.add(k);
                return next;
            });
            if (idx == currentIdx) {
                currentLen++;
            } else {
                if (currentLen > 0) {
                    runIndices.add(currentIdx);
                    runLengths.add(currentLen);
                }
                currentIdx = idx;
                currentLen = 1;
            }
        }
        if (currentLen > 0) {
            runIndices.add(currentIdx);
            runLengths.add(currentLen);
        }

        int[] indices = new int[runIndices.size()];
        int[] lengths = new int[runLengths.size()];
        for (int i = 0; i < runIndices.size(); i++) {
            indices[i] = runIndices.get(i);
            lengths[i] = runLengths.get(i);
        }
        return new EncodedBlocks(palette, indices, lengths);
    }
}
