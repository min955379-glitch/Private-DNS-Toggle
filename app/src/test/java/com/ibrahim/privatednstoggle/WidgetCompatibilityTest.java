package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Check both themes use RemoteViews-safe views and retain stable control IDs. */
public class WidgetCompatibilityTest {
    private Element layout(String name) throws Exception {
        File file = new File("src/main/res/layout/" + name + ".xml");
        if (!file.exists()) file = new File("app/" + file.getPath());
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getDocumentElement();
    }

    private Element find(Element root, String id) {
        NodeList nodes = root.getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element node = (Element) nodes.item(i);
            assertTrue("Only RemoteViews-safe layout, text and image controls",
                    node.getTagName().equals("LinearLayout") || node.getTagName().equals("TextView")
                            || node.getTagName().equals("ImageView"));
            if (node.getAttribute("android:id").equals("@+id/" + id)) return node;
        }
        fail("Missing widget control " + id);
        return null;
    }

    @Test public void layoutsKeepBalancedControlsAndCenteredRefresh() throws Exception {
        for (String theme : new String[]{"dark", "light"}) {
            Element root = layout("widget_layout_" + theme);
            assertEquals("LinearLayout", root.getTagName());
            for (String id : new String[]{"widget_status", "widget_latency", "widget_dot", "widget_refresh", "widget_on", "widget_off"}) {
                assertNotNull(find(root, id));
            }
            Element on = find(root, "widget_on"), off = find(root, "widget_off");
            assertEquals("0dp", on.getAttribute("android:layout_width"));
            assertEquals(on.getAttribute("android:layout_width"), off.getAttribute("android:layout_width"));
            assertEquals("1", on.getAttribute("android:layout_weight"));
            assertEquals(on.getAttribute("android:layout_weight"), off.getAttribute("android:layout_weight"));
            Element refresh = find(root, "widget_refresh");
            assertEquals("ImageView", refresh.getTagName());
            assertEquals("centerInside", refresh.getAttribute("android:scaleType"));
            assertEquals("@string/refresh_latency", refresh.getAttribute("android:contentDescription"));
            Element small = find(layout("widget_small_" + theme), "small_toggle");
            assertEquals("uniform", small.getAttribute("android:autoSizeTextType"));
        }
    }
}
