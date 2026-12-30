package com.pitchcraft.coach.tracking;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Small XML helpers shared by the Metrica EPTS and IDSSE parsers.
 *
 * DOM is used only for small files (match metadata ~12 KB, EPTS metadata
 * ~81 KB, IDSSE events ~700 KB). The IDSSE positions file (~400 MB) is
 * parsed with SAX in {@link IdsseParser} and never held in memory.
 *
 * javax.xml is available on both the JVM and Android, so these helpers work
 * in the app and in the plain-JUnit local harness.
 */
public final class XmlUtil {

    private XmlUtil() {
    }

    /** Parse an XML string into a DOM document. Throws on malformed XML. */
    public static Document parseXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        // No external entities: these files are local data, never untrusted
        // network XML — but defence in depth costs nothing. The feature
        // may be unsupported on some parsers; trySetFeature reports that
        // via its return value (ignored here — parsing continues).
        // Audit C-24: fail closed. If DOCTYPE cannot be disallowed the
        // parse is refused rather than continuing best-effort.
        if (!trySetFeature(factory,
                "http://apache.org/xml/features/disallow-doctype-decl", true)) {
            throw new IllegalStateException("XML parser cannot disallow DOCTYPE; refusing to parse.");
        }
        trySetFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
        trySetFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
        trySetFeature(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setExpandEntityReferences(false);
        factory.setXIncludeAware(false);
        factory.setNamespaceAware(false);
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }

    /**
     * Best-effort XXE hardening on a {@link DocumentBuilderFactory}. Returns true
     * when the feature was set, false when the parser does not support it.
     * The failure is a value, not a swallowed exception.
     */
    public static boolean trySetFeature(DocumentBuilderFactory factory, String name, boolean value) {
        try {
            factory.setFeature(name, value);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static Element firstChild(Element element, String tag) {
        for (int i = 0; i < element.getChildNodes().getLength(); i++) {
            Node node = element.getChildNodes().item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && node.getNodeName().equals(tag)) {
                return (Element) node;
            }
        }
        return null;
    }

    /** All descendant elements with the given tag, in document order. */
    public static List<Element> descendants(Element element, String tag) {
        List<Element> result = new ArrayList<>();
        for (int i = 0; i < element.getElementsByTagName(tag).getLength(); i++) {
            Node node = element.getElementsByTagName(tag).item(i);
            if (node instanceof Element) result.add((Element) node);
        }
        return result;
    }

    /** Text of the first descendant with the given tag, trimmed, or null. */
    public static String findText(Element element, String tag) {
        if (element.getElementsByTagName(tag).getLength() == 0) return null;
        String text = element.getElementsByTagName(tag).item(0).getTextContent();
        if (text == null) return null;
        text = text.trim();
        return text.isEmpty() ? null : text;
    }
}
