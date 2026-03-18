package m40code.engine.chanzi.builders;

import lombok.extern.slf4j.Slf4j;
import org.neo4j.graphdb.Label;
import org.neo4j.graphdb.Transaction;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import m40code.engine.chanzi.ChanziProjectScanner;
import m40code.engine.chanzi.graph.GraphSchema;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
public class ChanziXmlGraphBuilder {

    public BuildHints buildXml(Transaction tx, List<ChanziProjectScanner.SourceFile> xmlFiles) {
        BuildHints hints = new BuildHints();
        if (xmlFiles == null || xmlFiles.isEmpty()) {
            return hints;
        }

        for (ChanziProjectScanner.SourceFile f : xmlFiles) {
            byte[] bytes = f.readBytes();
            if (bytes == null || bytes.length == 0) {
                continue;
            }

            String fileNameLower = f.getFileName().toLowerCase(Locale.ROOT);
            if ("web.xml".equals(fileNameLower)) {
                parseWebXml(hints, bytes);
            }

            if (fileNameLower.endsWith(".xml") && containsMapper(bytes)) {
                parseMybatisMapper(hints, bytes);
            }

            createXmlKeyValueNodes(tx, f.getDisplayPath(), f.getFileName(), bytes);
        }

        return hints;
    }

    private static boolean containsMapper(byte[] bytes) {
        String s;
        try {
            s = new String(bytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return false;
        }
        return s.contains("<mapper") || s.contains(":mapper");
    }

    private static void parseWebXml(BuildHints hints, byte[] bytes) {
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(bytes));

            NodeList servletClasses = doc.getElementsByTagName("servlet-class");
            for (int i = 0; i < servletClasses.getLength(); i++) {
                String cls = text(servletClasses.item(i));
                if (!cls.isBlank()) {
                    hints.webXmlServletClasses.add(simpleName(cls));
                    hints.webXmlServletClasses.add(cls);
                }
            }

            NodeList filterClasses = doc.getElementsByTagName("filter-class");
            for (int i = 0; i < filterClasses.getLength(); i++) {
                String cls = text(filterClasses.item(i));
                if (!cls.isBlank()) {
                    hints.webXmlFilterClasses.add(simpleName(cls));
                    hints.webXmlFilterClasses.add(cls);
                }
            }
        } catch (Exception ignore) {
        }
    }

    private static void parseMybatisMapper(BuildHints hints, byte[] bytes) {
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
            NodeList mappers = doc.getElementsByTagName("mapper");
            if (mappers.getLength() == 0) {
                return;
            }

            Element mapper = (Element) mappers.item(0);
            String namespace = mapper.getAttribute("namespace");
            String typeName = simpleName(namespace);
            if (typeName.isBlank()) {
                return;
            }

            for (String tag : new String[]{"select", "update", "insert", "delete"}) {
                NodeList nodes = mapper.getElementsByTagName(tag);
                for (int i = 0; i < nodes.getLength(); i++) {
                    Element el = (Element) nodes.item(i);
                    String id = el.getAttribute("id");
                    if (id == null || id.isBlank()) {
                        continue;
                    }
                    hints.addMethodArgLabel(typeName, id, "MybatisMethodArg");

                    String sql = el.getTextContent();
                    if (sql != null && sql.contains("${")) {
                        hints.addMethodArgLabel(typeName, id, "MybatisXmlUnsafeArg");
                    }
                }
            }
        } catch (Exception ignore) {
        }
    }

    private static void createXmlKeyValueNodes(Transaction tx, String filePath, String fileName, byte[] bytes) {
        String text;
        try {
            text = new String(bytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return;
        }

        String[] lines = text.split("\\R", -1);
        int limit = Math.min(lines.length, 5000);
        for (int i = 0; i < limit; i++) {
            String line = lines[i];
            if (line == null) {
                continue;
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("<!--")) {
                continue;
            }

            String tag = tagName(trimmed);

            String name = attrValue(trimmed, "name");
            String value = attrValue(trimmed, "value");
            if (name != null && !name.isBlank() && value != null) {
                var n = tx.createNode(Label.label(GraphSchema.Labels.XML_ELEMENT));
                n.setProperty(GraphSchema.Props.NAME, name);
                n.setProperty(GraphSchema.Props.QNAME, name);
                n.setProperty(GraphSchema.Props.VALUE, value);
                n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, i + 1);
            }

            String classValue = attrValue(trimmed, "class");
            if (classValue != null && !classValue.isBlank()) {
                var n = tx.createNode(Label.label(GraphSchema.Labels.XML_ELEMENT));
                n.setProperty(GraphSchema.Props.QNAME, tag);
                n.setProperty(GraphSchema.Props.INNER_TEXT, classValue);
                n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, i + 1);
            }

            for (String k : new String[]{"password", "passwd", "secret", "secretKey", "apiKey", "token"}) {
                String v = attrValue(trimmed, k);
                if (v != null && !v.isBlank()) {
                    var n = tx.createNode(Label.label(GraphSchema.Labels.XML_ELEMENT));
                    n.setProperty(GraphSchema.Props.QNAME, k);
                    n.setProperty(GraphSchema.Props.NAME, k);
                    n.setProperty(GraphSchema.Props.VALUE, v);
                    n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                    n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                    n.setProperty(GraphSchema.Props.START_LINE_NUMBER, i + 1);
                }
            }

            String innerText = innerText(trimmed);
            if (!innerText.isBlank()) {
                var n = tx.createNode(Label.label(GraphSchema.Labels.XML_ELEMENT));
                n.setProperty(GraphSchema.Props.QNAME, tag);
                n.setProperty(GraphSchema.Props.INNER_TEXT, innerText);
                n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, i + 1);
            }
        }
    }

    private static String tagName(String line) {
        if (line == null || line.isBlank()) {
            return "";
        }
        int lt = line.indexOf('<');
        if (lt < 0) {
            return "";
        }
        int start = lt + 1;
        while (start < line.length() && Character.isWhitespace(line.charAt(start))) {
            start++;
        }
        if (start >= line.length()) {
            return "";
        }

        int end = start;
        while (end < line.length()) {
            char c = line.charAt(end);
            if (Character.isWhitespace(c) || c == '>' || c == '/' || c == '?') {
                break;
            }
            end++;
        }
        if (end <= start) {
            return "";
        }
        return line.substring(start, end);
    }

    private static String innerText(String line) {
        if (line == null || line.isBlank()) {
            return "";
        }
        int gt = line.indexOf('>');
        if (gt < 0) {
            return "";
        }
        int lt = line.indexOf('<', gt + 1);
        if (lt < 0) {
            return "";
        }
        String t = line.substring(gt + 1, lt).trim();
        return t;
    }

    private static String attrValue(String line, String attr) {
        if (line == null || attr == null || attr.isBlank()) {
            return null;
        }
        String needle = attr + "=\"";
        int idx = line.indexOf(needle);
        if (idx < 0) {
            return null;
        }
        int start = idx + needle.length();
        int end = line.indexOf('"', start);
        if (end < 0) {
            return null;
        }
        return line.substring(start, end);
    }

    private static String text(Node n) {
        if (n == null) {
            return "";
        }
        String t = n.getTextContent();
        return t == null ? "" : t.trim();
    }

    private static String simpleName(String fqcn) {
        if (fqcn == null) {
            return "";
        }
        String s = fqcn.trim();
        int idx = s.lastIndexOf('.');
        return idx >= 0 ? s.substring(idx + 1) : s;
    }

    public static class BuildHints {
        public final Set<String> webXmlServletClasses = new HashSet<>();
        public final Set<String> webXmlFilterClasses = new HashSet<>();
        public final Map<String, Map<String, Set<String>>> methodArgLabels = new HashMap<>();

        public static BuildHints merge(BuildHints a, BuildHints b) {
            if (a == null) {
                return b == null ? new BuildHints() : b;
            }
            if (b == null) {
                return a;
            }

            BuildHints out = new BuildHints();
            out.webXmlServletClasses.addAll(a.webXmlServletClasses);
            out.webXmlServletClasses.addAll(b.webXmlServletClasses);
            out.webXmlFilterClasses.addAll(a.webXmlFilterClasses);
            out.webXmlFilterClasses.addAll(b.webXmlFilterClasses);

            out.methodArgLabels.putAll(a.methodArgLabels);
            for (var e : b.methodArgLabels.entrySet()) {
                out.methodArgLabels
                    .computeIfAbsent(e.getKey(), k -> new HashMap<>())
                    .putAll(e.getValue());
            }
            return out;
        }

        public void addMethodArgLabel(String typeName, String methodName, String label) {
            methodArgLabels
                .computeIfAbsent(typeName, k -> new HashMap<>())
                .computeIfAbsent(methodName, k -> new HashSet<>())
                .add(label);
        }
    }
}
