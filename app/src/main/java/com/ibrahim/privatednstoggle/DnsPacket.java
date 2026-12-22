package com.ibrahim.privatednstoggle;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Minimal DNS A query and response validation for a fresh random example.com name. */
final class DnsPacket {
    private DnsPacket() { }

    static String queryName(long nonce) {
        return String.format(Locale.ROOT, "%016x.example.com", nonce);
    }

    static byte[] query(int id, String name) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write((id >>> 8) & 255); out.write(id & 255);
        out.write(1); out.write(0); // standard recursive query
        out.write(0); out.write(1); // one question
        for (int i = 0; i < 6; i++) out.write(0);
        for (String part : name.split("\\.")) {
            byte[] label = part.getBytes(StandardCharsets.US_ASCII);
            if (label.length == 0 || label.length > 63) throw new IOException("Bad DNS label");
            out.write(label.length); out.write(label);
        }
        out.write(0); out.write(0); out.write(1); out.write(0); out.write(1); // A IN
        return out.toByteArray();
    }

    /** A valid NXDOMAIN is a reply too; reject mismatched, truncated, or error replies. */
    static boolean validResponse(byte[] packet, int id, byte[] query) {
        if (packet == null || query == null || packet.length < 12 || query.length < 17) return false;
        if (u16(packet, 0) != (id & 0xffff)) return false;
        int flags = u16(packet, 2), rcode = flags & 15;
        if ((flags & 0x8000) == 0 || (flags & 0x7800) != 0
                || (flags & 0x0200) != 0 || (rcode != 0 && rcode != 3)
                || u16(packet, 4) != 1) return false;
        // The question in normal DNS replies is echoed; compare case-insensitively.
        // A compressed/malformed question is treated as an unverified reply.
        if (packet.length < query.length) return false;
        for (int i = 12; i < query.length; i++) {
            int a = packet[i] & 255, b = query[i] & 255;
            if (a >= 'A' && a <= 'Z') a += 32;
            if (b >= 'A' && b <= 'Z') b += 32;
            if (a != b) return false;
        }
        // Check that each declared answer/authority/additional record is complete.
        int offset = query.length;
        int records = u16(packet, 6) + u16(packet, 8) + u16(packet, 10);
        for (int i = 0; i < records; i++) {
            offset = skipName(packet, offset);
            if (offset < 0 || offset + 10 > packet.length) return false;
            int size = u16(packet, offset + 8);
            offset += 10;
            if (size > packet.length - offset) return false;
            offset += size;
        }
        return offset == packet.length;
    }

    private static int skipName(byte[] packet, int offset) {
        while (offset < packet.length) {
            int size = packet[offset] & 255;
            if (size == 0) return offset + 1;
            if ((size & 0xc0) == 0xc0) {
                if (offset + 1 >= packet.length) return -1;
                int target = ((size & 0x3f) << 8) | (packet[offset + 1] & 255);
                return target >= 12 && target < offset ? offset + 2 : -1;
            }
            if (size > 63 || offset + 1 + size > packet.length) return -1;
            offset += 1 + size;
        }
        return -1;
    }

    private static int u16(byte[] bytes, int offset) {
        return ((bytes[offset] & 255) << 8) | (bytes[offset + 1] & 255);
    }
}
