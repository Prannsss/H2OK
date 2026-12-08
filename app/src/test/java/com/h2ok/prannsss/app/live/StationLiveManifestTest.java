package com.h2ok.prannsss.app.live;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * The manifest declares the live service the way a phone needs: a missing foreground service type
 * crashes on Android 14, an exported service lets other apps start it.
 */
public class StationLiveManifestTest {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    private static Document manifest() throws Exception {
        File file = new File("src/main/AndroidManifest.xml");
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(file);
    }

    private static Element componentNamed(Document doc, String tag, String name) {
        NodeList nodes = doc.getElementsByTagName(tag);
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (name.equals(element.getAttributeNS(ANDROID_NS, "name"))) {
                return element;
            }
        }
        return null;
    }

    @Test
    public void theServiceIsDeclaredNotExportedWithTheSpecialUseType() throws Exception {
        Element service = componentNamed(manifest(), "service", ".live.StationLiveService");

        assertNotNull("StationLiveService must be declared", service);
        assertEquals("false", service.getAttributeNS(ANDROID_NS, "exported"));
        assertEquals("specialUse", service.getAttributeNS(ANDROID_NS, "foregroundServiceType"));
    }

    @Test
    public void theSpecialUseSubtypePropertyDescribesTheService() throws Exception {
        Element service = componentNamed(manifest(), "service", ".live.StationLiveService");
        assertNotNull(service);

        NodeList properties = service.getElementsByTagName("property");
        assertEquals(1, properties.getLength());
        Element property = (Element) properties.item(0);
        assertEquals("android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE", property.getAttributeNS(ANDROID_NS, "name"));
        assertEquals("Shows new water orders to the station owner instantly while the station is open",
                property.getAttributeNS(ANDROID_NS, "value"));
    }

    @Test
    public void theForegroundServicePermissionsAreRequested() throws Exception {
        Document doc = manifest();

        assertNotNull(componentNamed(doc, "uses-permission", "android.permission.FOREGROUND_SERVICE"));
        assertNotNull(componentNamed(doc, "uses-permission", "android.permission.FOREGROUND_SERVICE_SPECIAL_USE"));
    }

    @Test
    public void theStopReceiverIsNotExported() throws Exception {
        Element receiver = componentNamed(manifest(), "receiver", ".live.StationLiveStopReceiver");

        assertNotNull(receiver);
        assertEquals("false", receiver.getAttributeNS(ANDROID_NS, "exported"));
        assertTrue("it takes no outside intent filter", receiver.getElementsByTagName("intent-filter").getLength() == 0);
    }
}
