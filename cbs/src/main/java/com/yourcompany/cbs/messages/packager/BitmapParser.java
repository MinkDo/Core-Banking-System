package com.yourcompany.cbs.messages.packager;
import java.util.*;

public class BitmapParser {

    public static class BitmapResult {
        public List<String> bitmapsHex;
        public BitSet combinedBits;
        public int totalLength;

        public BitmapResult(List<String> bitmapsHex, BitSet combinedBits, int totalLength) {
            this.bitmapsHex = bitmapsHex;
            this.combinedBits = combinedBits;
            this.totalLength = totalLength;
        }
    }

    // Chuyển hex-string (VD: "8220...") thành BitSet (bit 1 -> index 0)
    private static BitSet hexStringToBitSet(String hex) {
        byte[] bytes = ISOUtil.hex2byte(hex);
        BitSet bits = new BitSet(bytes.length * 8);
        for (int byteIdx = 0; byteIdx < bytes.length; byteIdx++) {
            for (int bit = 0; bit < 8; bit++) {
                if ((bytes[byteIdx] & (0x80 >>> bit)) != 0) {
                    bits.set(byteIdx * 8 + bit);
                }
            }
        }
        return bits;
    }

    public static BitmapResult parseBitmaps(byte[] message, int offset) {
        List<String> bitmapList = new ArrayList<>();
        BitSet combinedBits = new BitSet(192);

        int currentOffset = offset;
        boolean hasNext = true;
        int bitmapIndex = 0;

        while (hasNext && bitmapIndex < 3) {
            // Cần ít nhất 8 byte (binary) hoặc 16 ký tự ASCII hex
            if (message.length < currentOffset + 8) {
                throw new RuntimeException("Message too short for bitmap #" + (bitmapIndex + 1));
            }

            // Phát hiện ASCII-hex (16 ký tự) hay Binary (8 bytes).
            boolean asciiMode = true;
            int checkLen = Math.min(message.length, currentOffset + 16);
            for (int i = currentOffset; i < checkLen; i++) {
                int v = message[i] & 0xFF;
                boolean isDigit = (v >= '0' && v <= '9');
                boolean isUpperAtoF = (v >= 'A' && v <= 'F');
                boolean isLowerAtoF = (v >= 'a' && v <= 'f');
                if (!(isDigit || isUpperAtoF || isLowerAtoF)) {
                    asciiMode = false;
                    break;
                }
            }

            byte[] bitmapBytes;
            String bitmapHex;

            if (asciiMode) {
                // ASCII hex: 16 chars -> represents 8 bytes
                if (message.length < currentOffset + 16)
                    throw new RuntimeException("Not enough ASCII chars for bitmap");
                bitmapBytes = Arrays.copyOfRange(message, currentOffset, currentOffset + 16);
                bitmapHex = new String(bitmapBytes); // already hex string
                currentOffset += 16;
            } else {
                // Binary: 8 bytes -> convert to hex string
                if (message.length < currentOffset + 8)
                    throw new RuntimeException("Not enough binary bytes for bitmap");
                byte[] bin = Arrays.copyOfRange(message, currentOffset, currentOffset + 8);
                bitmapHex = ISOUtil.hexString(bin).toUpperCase();
                currentOffset += 8;
            }

            bitmapHex = bitmapHex.toUpperCase();
            bitmapList.add(bitmapHex);

            // Chuyển HEX -> BitSet
            BitSet bits = hexStringToBitSet(bitmapHex);

            // copy 64 bits vào combinedBits (vị trí theo bitmapIndex)
            for (int i = 0; i < 64; i++) {
                if (bits.get(i)) combinedBits.set(bitmapIndex * 64 + i);
            }

            // nếu bit 1 (index 0) bật => có bitmap tiếp theo
            hasNext = bits.get(0);
            bitmapIndex++;
        }

        int totalLen = currentOffset - offset;

        // Debug trực tiếp - in ra hex của từng bitmap và danh sách field active (1-based)
        System.out.println("===== BITMAP DEBUG =====");
        for (int i = 0; i < bitmapList.size(); i++) {
            System.out.println("Bitmap #" + (i + 1) + ": " + bitmapList.get(i));
        }
        List<Integer> active = new ArrayList<>();
        // combinedBits index 0 -> field 1, index i -> field i+1
        for (int i = 0; i < combinedBits.length(); i++) {
            if (combinedBits.get(i)) active.add(i + 1);
        }
        System.out.println("Active Fields: " + active);
        System.out.println("========================");

        return new BitmapResult(bitmapList, combinedBits, totalLen);
    }
}
