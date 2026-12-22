package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class LayerModeTest {
    @Test public void defaultAndPersistedIndexesAreStable() {
        assertEquals(LayerMode.DIRECT, LayerMode.fromIndex(0));
        assertEquals(LayerMode.ACCESSIBILITY, LayerMode.fromIndex(1));
        assertEquals(LayerMode.DIRECT, LayerMode.fromIndex(-1));
        assertEquals(LayerMode.DIRECT, LayerMode.fromIndex(9));
        assertEquals(0, LayerMode.DIRECT.index());
        assertEquals(1, LayerMode.ACCESSIBILITY.index());
    }

    @Test public void accessibilitySelectionNeverAttemptsDirectWrite() {
        assertTrue(LayerMode.DIRECT.tryDirect());
        assertFalse(LayerMode.ACCESSIBILITY.tryDirect());
    }

    @Test public void pendingAutomationBlocksConflictingToggles() {
        assertTrue(LayerMode.isBusy(true, 1000, 2000, 180000));
        assertFalse(LayerMode.isBusy(false, 1000, 2000, 180000));
        assertFalse(LayerMode.isBusy(true, 0, 2000, 180000));
        assertFalse(LayerMode.isBusy(true, 1000, 181000, 180000));
    }

    @Test public void bothLocalesShowOnlyTwoNamesInRoutingOrder() throws Exception {
        for (String locale : new String[]{"values", "values-ur"}) {
            String[] expected = locale.equals("values")
                    ? new String[]{"Direct mode", "Accessibility mode"}
                    : new String[]{"ڈائریکٹ موڈ", "ایکسیسبلٹی موڈ"};
            File file = new File("src/main/res/" + locale + "/strings.xml");
            if (!file.exists()) file = new File("app/" + file.getPath());
            NodeList arrays = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(file).getElementsByTagName("string-array");
            NodeList items = null;
            for (int i = 0; i < arrays.getLength(); i++) {
                Element array = (Element) arrays.item(i);
                if ("layer_mode_names".equals(array.getAttribute("name"))) {
                    items = array.getElementsByTagName("item");
                    break;
                }
            }
            assertNotNull(items);
            assertEquals(expected.length, items.getLength());
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], items.item(i).getTextContent());
            }
        }
    }
}
