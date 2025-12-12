package com.yourcompany.cbs.messages.packager;

/**
 * Header layout (8 bytes):
 *  H1: 3 chars  -> fixed "A4M"
 *  H2: 2 digits -> decimal
 *  H3: 3 digits -> decimal
 */
public class HeaderParser {
    public static final int HEADER_LENGTH = 8;

    public static class Header {
        public String h1; // will be "A4M"
        public int h2;
        public int h3;
        @Override
        public String toString() {
            return "Header[h1=" + h1 + ", h2=" + h2 + ", h3=" + h3 + "]";
        }
    }

    // Parse exactly 8 bytes
    public static Header parse(byte[] headerBytes) throws IllegalArgumentException {
        if (headerBytes == null || headerBytes.length < HEADER_LENGTH) {
            throw new IllegalArgumentException("Header must be " + HEADER_LENGTH + " bytes");
        }
        Header h = new Header();
        h.h1 = new String(headerBytes, 0, 3);
        try {
            h.h2 = Integer.parseInt(new String(headerBytes, 3, 2).trim());
        } catch (NumberFormatException e) { h.h2 = 0; }
        try {
            h.h3 = Integer.parseInt(new String(headerBytes, 5, 3).trim());
        } catch (NumberFormatException e) { h.h3 = 0; }
        return h;
    }

    // Build header bytes; H1 forced to "A4M" if null/empty
    public static byte[] build(Header h) {
        String h1 ="A4M";
        String h2s = (h != null) ? String.format("%02d", h.h2) : "00";
        String h3s = (h != null) ? String.format("%03d", h.h3) : "000";

        String combined = h1 + h2s + h3s;
        return combined.getBytes();
    }

    private static String padRight(String s, int len) {
        if (s == null) s = "";
        if (s.length() >= len) return s.substring(0, len);
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < len) sb.append(' ');
        return sb.toString();
    }
}

