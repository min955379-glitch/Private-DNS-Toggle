package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class DnsProfilesTest {
    @Test public void defaultIsAdGuardDns() {
        assertEquals("dns.adguard-dns.com", DnsProfiles.host(0));
        assertEquals("ad_blocking", DnsProfiles.id(0));
        assertEquals(0, DnsProfiles.clamp(-5));
        assertEquals(0, DnsProfiles.clamp(999));
        assertEquals("custom", DnsProfiles.id(DnsProfiles.CUSTOM_INDEX));
    }

    @Test public void onlyRequestedCategoriesAndTheirHostsArePresent() {
        assertArrayEquals(new String[] {
                "dns.adguard-dns.com", "family.adguard-dns.com", "one.one.one.one",
                "p2.freedns.controld.com", "dns.quad9.net"
        }, DnsProfiles.HOSTS);
        assertEquals(5, DnsProfiles.count());
        assertEquals(DnsProfiles.IDS.length, DnsProfiles.HOSTS.length);
        assertEquals(DnsProfiles.TEST_URLS.length, DnsProfiles.HOSTS.length);
        for (int i = 0; i < DnsProfiles.count(); i++) {
            String h = DnsProfiles.host(i);
            assertTrue("invalid host: " + h, DnsProfiles.isValidHostname(h));
            assertEquals(i, DnsProfiles.indexOfHost(h));
        }
    }

    @Test public void oldSelectionsNeverTurnIntoUnrelatedNewProfiles() {
        int[] expected = {0, 1, 0, 2, 0, 0, 0, 4, 0, 3};
        for (int i = 0; i < expected.length; i++) {
            assertEquals("legacy index " + i, expected[i], DnsProfiles.fromLegacyIndex(i));
        }
        assertEquals(0, DnsProfiles.fromLegacyIndex(-1));
        assertEquals(0, DnsProfiles.fromLegacyIndex(999));
    }

    @Test public void dropdownNamesMatchHostOrderInBothLocales() throws Exception {
        for (String locale : new String[]{"values", "values-ur"}) {
            String[] expected = locale.equals("values")
                    ? new String[]{"Ad Blocking", "Family / Adult Blocking", "Fast Web Loading", "All Tracking Blocking", "Security / Malware Blocking"}
                    : new String[]{"اشتہارات بلاک کریں", "خاندانی / بالغ مواد بلاک کریں", "تیز ویب لوڈنگ", "ٹریکنگ بلاک کریں", "سیکیورٹی / میلویئر بلاک کریں"};
            File file = new File("src/main/res/" + locale + "/strings.xml");
            if (!file.exists()) file = new File("app/" + file.getPath());
            NodeList arrays = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(file).getElementsByTagName("string-array");
            NodeList items = null;
            for (int i = 0; i < arrays.getLength(); i++) {
                Element array = (Element) arrays.item(i);
                if ("profile_names".equals(array.getAttribute("name"))) {
                    items = array.getElementsByTagName("item");
                    break;
                }
            }
            assertNotNull(items);
            assertEquals(DnsProfiles.count(), items.getLength());
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], items.item(i).getTextContent());
            }
        }
    }

    @Test public void rejectsRawIpsSchemesPortsSpacesAndBadLabels() {
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("1.1.1.1"));
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("8.8.8.8"));
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("999.999.999.999"));
        assertEquals(DnsProfiles.HostError.IP_ADDRESS, DnsProfiles.validateHostname("2606:4700:4700::1111"));
        assertEquals(DnsProfiles.HostError.NUMERIC_TLD, DnsProfiles.validateHostname("dns.123"));
        assertEquals(DnsProfiles.HostError.SCHEME, DnsProfiles.validateHostname("https://dns.google"));
        assertEquals(DnsProfiles.HostError.SCHEME, DnsProfiles.validateHostname("tls://one.one.one.one"));
        assertEquals(DnsProfiles.HostError.PATH_OR_PORT, DnsProfiles.validateHostname("dns.google:853"));
        assertEquals(DnsProfiles.HostError.PATH_OR_PORT, DnsProfiles.validateHostname("dns.google/dns-query"));
        assertEquals(DnsProfiles.HostError.SPACES, DnsProfiles.validateHostname("dns. google"));
        assertEquals(DnsProfiles.HostError.EMPTY, DnsProfiles.validateHostname("   "));
        assertEquals(DnsProfiles.HostError.NO_DOT, DnsProfiles.validateHostname("localhost"));
        assertEquals(DnsProfiles.HostError.BAD_LABEL, DnsProfiles.validateHostname("-bad.dns.com"));
        assertEquals(DnsProfiles.HostError.BAD_LABEL, DnsProfiles.validateHostname("dns..google"));
        assertFalse(DnsProfiles.isValidHostname("1.1.1.1"));
        assertFalse(DnsProfiles.isValidHostname("https://dns.adguard-dns.com"));
    }

    @Test public void acceptsValidCustomAndNextDnsHostnames() {
        assertTrue(DnsProfiles.isValidHostname("abc123.dns.nextdns.io"));
        assertTrue(DnsProfiles.isValidHostname("  dns.google  "));
        assertEquals("dns.google", DnsProfiles.normalizeHostname("  DNS.GOOGLE "));
        assertEquals(DnsProfiles.HostError.NONE, DnsProfiles.validateHostname("my-phone-1.dns.nextdns.io"));
    }
}
