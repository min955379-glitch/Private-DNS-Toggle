package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public class DnsPacketTest {
    @Test public void uniqueNamesAndValidReplies() throws Exception {
        assertNotEquals(DnsPacket.queryName(1), DnsPacket.queryName(2));
        byte[] q = DnsPacket.query(0x1234, DnsPacket.queryName(42));
        byte[] reply = Arrays.copyOf(q, q.length);
        reply[2] = (byte) 0x81; reply[3] = (byte) 0x80;
        assertTrue(DnsPacket.validResponse(reply, 0x1234, q));
        reply[3] = (byte) 0x83; // NXDOMAIN remains a valid DNS reply.
        assertTrue(DnsPacket.validResponse(reply, 0x1234, q));
        reply[3] = (byte) 0x82; // server failure
        assertFalse(DnsPacket.validResponse(reply, 0x1234, q));
    }
    @Test public void rejectsDeclaredRecordsThatAreIncomplete() throws Exception {
        byte[] query = DnsPacket.query(9, DnsPacket.queryName(8));
        byte[] reply = Arrays.copyOf(query, query.length + 16);
        reply[2] = (byte) 0x81; reply[3] = (byte) 0x80;
        reply[7] = 1;
        int p = query.length;
        reply[p] = (byte) 0xc0; reply[p + 1] = 12;
        reply[p + 3] = 1; reply[p + 5] = 1;
        reply[p + 11] = 4;
        assertTrue(DnsPacket.validResponse(reply, 9, query));
        assertFalse(DnsPacket.validResponse(Arrays.copyOf(reply, reply.length - 1), 9, query));
        reply[p + 1] = (byte) 0xff;
        assertFalse(DnsPacket.validResponse(reply, 9, query));
    }
    @Test public void rejectSpoofedMalformedAndTruncatedResponses() throws Exception {
        byte[] q = DnsPacket.query(1, DnsPacket.queryName(7));
        byte[] reply = Arrays.copyOf(q, q.length);
        assertFalse(DnsPacket.validResponse(reply, 1, q)); // not a response
        reply[2] = (byte) 0x81; reply[3] = (byte) 0x80;
        assertFalse(DnsPacket.validResponse(reply, 2, q));
        assertFalse(DnsPacket.validResponse(Arrays.copyOf(reply, 11), 1, q));
        reply[2] = (byte) 0x83; // truncated
        assertFalse(DnsPacket.validResponse(reply, 1, q));
        reply[2] = (byte) 0x81; reply[13] ^= 1;
        assertFalse(DnsPacket.validResponse(reply, 1, q));
    }
}
