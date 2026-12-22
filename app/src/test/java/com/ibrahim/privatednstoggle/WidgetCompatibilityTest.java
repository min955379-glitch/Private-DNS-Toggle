package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Both themes retain the same RemoteViews-safe controls and receiver IDs. */
public class WidgetCompatibilityTest {
    @Test public void layoutsUseFrameworkViewsAndKeepAllControls() throws Exception {
        for (String theme : new String[]{"dark", "light"}) {
            File file = new File("src/main/res/layout/widget_layout_" + theme + ".xml");
            if (!file.exists()) file = new File("app/" + file.getPath());
            Element root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(file).getDocumentElement();
            assertEquals("LinearLayout", root.getTagName());
            NodeList nodes = root.getElementsByTagName("*");
            boolean status = false, on = false, off = false;
            for (int i = 0; i < nodes.getLength(); i++) {
                Element node = (Element) nodes.item(i);
                assertTrue("Only standard RemoteViews layouts and labels",
                        node.getTagName().equals("LinearLayout") || node.getTagName().equals("TextView"));
                String id = node.getAttribute("android:id");
                if (id.equals("@+id/widget_status")) status = true;
                if (id.equals("@+id/widget_on")) on = true;
                if (id.equals("@+id/widget_off")) off = true;
            }
            assertTrue(status && on && off);
        }
    }
}
