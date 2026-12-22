package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class WidgetStatusTest {
    private static final String[] NAMES = {
        "Ad Blocking", "Family / Adult Blocking", "Fast Web Loading",
        "All Tracking Blocking", "Security / Malware Blocking"
    };

    @Test public void displaysNameForEachActualConfiguredHost() {
        for (int i = 0; i < DnsProfiles.count(); i++) {
            DnsState state = new DnsState("hostname", DnsProfiles.host(i));
            assertEquals(NAMES[i], WidgetStatus.activeProviderName(state, NAMES, "Other provider"));
        }
        DnsState mixedCase = new DnsState("hostname", " DNS.ADGUARD-DNS.COM ");
        assertEquals("Ad Blocking", WidgetStatus.activeProviderName(mixedCase, NAMES, "Other provider"));
    }

    @Test public void unknownActiveHostnameIsNotExposedOrMisidentified() {
        DnsState state = new DnsState("hostname", "private.example.com");
        assertEquals("Other provider", WidgetStatus.activeProviderName(state, NAMES, "Other provider"));
        assertEquals("Other provider", WidgetStatus.activeProviderName(
                new DnsState("hostname", DnsProfiles.host(4)), new String[]{"Ad Blocking"}, "Other provider"));
    }

    @Test public void offLabelContainsOnlyLocalizedDnsOff() throws Exception {
        for (String locale : new String[]{"values", "values-ur"}) {
            File file = new File("src/main/res/" + locale + "/strings.xml");
            if (!file.exists()) file = new File("app/" + file.getPath());
            NodeList strings = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(file).getElementsByTagName("string");
            String label = null;
            for (int i = 0; i < strings.getLength(); i++) {
                Element element = (Element) strings.item(i);
                if ("widget_status_off".equals(element.getAttribute("name"))) {
                    label = element.getTextContent();
                    break;
                }
            }
            assertEquals(locale.equals("values") ? "DNS OFF" : "DNS آف", label);
        }
    }

    @Test public void offAutomaticAndEmptyHostDoNotShowAProvider() {
        assertNull(WidgetStatus.activeProviderName(new DnsState("off", DnsProfiles.host(0)), NAMES, "Other"));
        assertNull(WidgetStatus.activeProviderName(new DnsState("opportunistic", DnsProfiles.host(0)), NAMES, "Other"));
        assertNull(WidgetStatus.activeProviderName(new DnsState("hostname", ""), NAMES, "Other"));
        assertNull(WidgetStatus.activeProviderName(new DnsState("unknown", DnsProfiles.host(0)), NAMES, "Other"));
    }
}
