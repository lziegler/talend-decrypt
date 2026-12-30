package talenddecrypt;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Lists the properties of every component, context, connection or other element in Talend XML files
 * that has an encrypted value which isn't empty, as CSV with one row per property.
 */
class CsvReport {
    private final TalendDecrypt decrypter;
    private final DocumentBuilder parser;
    private final StringBuilder out = new StringBuilder();

    CsvReport(TalendDecrypt decrypter) throws ParserConfigurationException {
        this.decrypter = decrypter;
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setCoalescing(true);
        parser = factory.newDocumentBuilder();
        parser.setErrorHandler(new DefaultHandler()); // throws errors without printing them
        addRow("file", "location", "name", "value", "key", "error");
    }

    /** Adds a file, or every .item file in a folder and its subfolders. */
    void add(Path path) throws IOException {
        List<Path> files = List.of(path);
        if (Files.isDirectory(path)) {
            try (Stream<Path> tree = Files.walk(path)) {
                files = tree.filter(file -> file.toString().endsWith(".item") && Files.isRegularFile(file))
                        .sorted().collect(Collectors.toList());
            }
        }
        for (Path file : files) {
            try {
                addElement(file.toString(), "", parser.parse(file.toFile()).getDocumentElement());
            } catch (SAXException e) {
                decrypter.failed++;
                addRow(file.toString(), "", "", "", "", "Not valid XML: " + e.getMessage());
            }
        }
    }

    private void addElement(String file, String parentPath, Element element) {
        String path = parentPath + "/" + element.getTagName();
        List<Element> children = children(element);
        List<String[]> properties = new ArrayList<>();
        if (element.getTagName().equals("node")) {
            collect(element, properties);
            addProperties(file, "component " + uniqueName(element, children), properties);
        } else if (children.stream().anyMatch(child -> child.getTagName().equals("contextParameter"))) {
            collect(element, properties);
            addProperties(file, "context " + element.getAttribute("name"), properties);
        } else if (element.getTagName().equals("parameters")) {
            collect(element, properties);
            addProperties(file, "job settings", properties);
        } else {
            attributes(element).forEach((name, value) -> properties.add(new String[] {name, value}));
            addText(element, properties);
            addProperties(file, path, properties);
            children.forEach(child -> addElement(file, path, child));
        }
    }

    /** Collects the properties in an element and everything below it. */
    private static void collect(Element element, List<String[]> properties) {
        Map<String, String> attributes = attributes(element);
        // Parameters have a name, and table cells an elementRef
        String name = attributes.getOrDefault("name", attributes.get("elementRef"));
        attributes.forEach((attribute, value) -> {
            if (attribute.equals("value") && !"LABEL".equals(attributes.get("field"))) {
                properties.add(new String[] {name == null ? attribute : name, value});
            } else if (TalendDecrypt.ENC_PATTERN.matcher(value).find()) {
                properties.add(new String[] {attribute, value});
            }
        });
        addText(element, properties);
        children(element).forEach(child -> collect(child, properties));
    }

    /** Text inside an element is only of interest if it is encrypted. */
    private static void addText(Element element, List<String[]> properties) {
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.TEXT_NODE && TalendDecrypt.ENC_PATTERN.matcher(child.getNodeValue()).find()) {
                properties.add(new String[] {element.getTagName(), child.getNodeValue().trim()});
            }
        }
    }

    /** Adds a row for each property that isn't empty, provided that at least one of them was encrypted. */
    private void addProperties(String file, String location, List<String[]> properties) {
        List<String[]> rows = new ArrayList<>();
        boolean hasEncrypted = false;
        for (String[] property : properties) {
            Matcher matcher = TalendDecrypt.ENC_PATTERN.matcher(property[1]);
            if (!matcher.find()) {
                if (!isEmpty(property[1])) {
                    rows.add(new String[] {file, location, property[0], property[1], "", ""});
                }
                continue;
            }
            do {
                String value = "";
                String error = "";
                try {
                    value = decrypter.decrypt(matcher.group(1), matcher.group(2));
                    decrypter.decrypted++;
                } catch (Exception e) {
                    error = e.toString();
                    decrypter.failed++;
                }
                if (!isEmpty(value) || !error.isEmpty()) {
                    rows.add(new String[] {file, location, property[0], value, matcher.group(1), error});
                    hasEncrypted = true;
                }
            } while (matcher.find());
        }
        if (hasEncrypted) {
            rows.forEach(this::addRow);
        }
    }

    /** Studio stores empty text as a pair of quotes, and encrypts it like any other in password properties. */
    private static boolean isEmpty(String value) {
        return value.isEmpty() || value.equals("\"\"");
    }

    private static String uniqueName(Element component, List<Element> parameters) {
        return parameters.stream()
                .filter(parameter -> parameter.getAttribute("name").equals("UNIQUE_NAME"))
                .map(parameter -> parameter.getAttribute("value"))
                .findFirst().orElse(component.getAttribute("componentName"));
    }

    private static Map<String, String> attributes(Element element) {
        Map<String, String> attributes = new LinkedHashMap<>();
        NamedNodeMap nodes = element.getAttributes();
        for (int i = 0; i < nodes.getLength(); i++) {
            if (!nodes.item(i).getNodeName().startsWith("xmlns")) {
                attributes.put(nodes.item(i).getNodeName(), nodes.item(i).getNodeValue());
            }
        }
        return attributes;
    }

    private static List<Element> children(Element element) {
        List<Element> children = new ArrayList<>();
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element) {
                children.add((Element) child);
            }
        }
        return children;
    }

    private void addRow(String... fields) {
        out.append(Stream.of(fields)
                .map(field -> field.matches("[\\w./:-]*") ? field : '"' + field.replace("\"", "\"\"") + '"')
                .collect(Collectors.joining(","))).append("\r\n");
    }

    @Override
    public String toString() {
        return out.toString();
    }
}
