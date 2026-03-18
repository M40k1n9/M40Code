package m40code.engine.chanzi.builders;

import org.neo4j.graphdb.Label;
import org.neo4j.graphdb.Transaction;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import m40code.engine.chanzi.ChanziProjectScanner;
import m40code.engine.chanzi.graph.GraphSchema;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChanziPomGraphBuilder {

    public int buildPom(Transaction tx, List<ChanziProjectScanner.SourceFile> pomFiles) {
        if (pomFiles == null || pomFiles.isEmpty()) {
            return 0;
        }

        int created = 0;
        for (ChanziProjectScanner.SourceFile f : pomFiles) {
            byte[] bytes = f.readBytes();
            if (bytes == null || bytes.length == 0) {
                continue;
            }

            PomModel model = parsePom(bytes);
            if (model == null) {
                continue;
            }

            for (Map.Entry<String, String> e : model.properties.entrySet()) {
                var n = tx.createNode(Label.label(GraphSchema.Labels.POM_PROPERTY));
                n.setProperty(GraphSchema.Props.NAME, e.getKey());
                n.setProperty(GraphSchema.Props.VALUE, e.getValue());
                n.setProperty(GraphSchema.Props.FILE_PATH, f.getDisplayPath());
                n.setProperty(GraphSchema.Props.FILE_NAME, f.getFileName());
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, 0);
                created++;
            }

            for (PomDependency d : model.dependencies) {
                String version = d.version == null ? "" : d.version;
                String realVersion = resolveVersion(version, model.properties);
                String realVersionNormalized = normalizeVersionForCompare(realVersion);

                var n = tx.createNode(Label.label(GraphSchema.Labels.POM_DEPENDENCY));
                n.setProperty(GraphSchema.Props.GROUP_ID, d.groupId == null ? "" : d.groupId);
                n.setProperty(GraphSchema.Props.ARTIFACT_ID, d.artifactId == null ? "" : d.artifactId);
                n.setProperty(GraphSchema.Props.VERSION, version);
                n.setProperty(GraphSchema.Props.REAL_VERSION, realVersion);
                n.setProperty(GraphSchema.Props.REAL_VERSION_NORMALIZED, realVersionNormalized);
                n.setProperty(GraphSchema.Props.FILE_PATH, f.getDisplayPath());
                n.setProperty(GraphSchema.Props.FILE_NAME, f.getFileName());
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, 0);
                created++;
            }
        }

        return created;
    }

    static String resolveVersion(String version, Map<String, String> properties) {
        if (version == null) {
            return "";
        }

        String v = version.trim();
        if (v.startsWith("${") && v.endsWith("}") && v.length() > 3) {
            String key = v.substring(2, v.length() - 1);
            String resolved = properties.get(key);
            return resolved == null ? "" : resolved;
        }

        return v;
    }

    static String normalizeVersionForCompare(String version) {
        if (version == null) {
            return "";
        }
        String v = version.trim();
        if (v.isEmpty()) {
            return "";
        }

        String[] parts = v.split("\\.");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append('.');
            }
            String p = parts[i];
            String digits = p.replaceAll("[^0-9]", "");
            if (digits.isEmpty()) {
                sb.append("0000");
            } else {
                int num;
                try {
                    num = Integer.parseInt(digits);
                } catch (Exception ignore) {
                    num = 0;
                }
                sb.append(String.format(Locale.ROOT, "%04d", num));
            }
        }
        return sb.toString();
    }

    static PomModel parsePom(byte[] bytes) {
        try {
            var dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(false);
            var db = dbf.newDocumentBuilder();
            var doc = db.parse(new ByteArrayInputStream(bytes));

            Map<String, String> props = new LinkedHashMap<>();
            NodeList propertiesNodes = doc.getElementsByTagName("properties");
            if (propertiesNodes.getLength() > 0) {
                Node p = propertiesNodes.item(0);
                NodeList children = p.getChildNodes();
                for (int i = 0; i < children.getLength(); i++) {
                    Node c = children.item(i);
                    if (c instanceof Element el) {
                        String name = el.getTagName();
                        String value = el.getTextContent();
                        if (name != null && !name.isBlank()) {
                            props.put(name.trim(), value == null ? "" : value.trim());
                        }
                    }
                }
            }

            java.util.List<PomDependency> deps = new java.util.ArrayList<>();
            NodeList dependencyNodes = doc.getElementsByTagName("dependency");
            for (int i = 0; i < dependencyNodes.getLength(); i++) {
                Node d = dependencyNodes.item(i);
                if (!(d instanceof Element el)) {
                    continue;
                }

                String groupId = textOfFirstChild(el, "groupId");
                String artifactId = textOfFirstChild(el, "artifactId");
                String version = textOfFirstChild(el, "version");
                if (groupId == null || artifactId == null) {
                    continue;
                }
                deps.add(new PomDependency(groupId.trim(), artifactId.trim(), version == null ? "" : version.trim()));
            }

            return new PomModel(props, deps);
        } catch (Exception ignore) {
            return null;
        }
    }

    private static String textOfFirstChild(Element root, String tagName) {
        NodeList list = root.getElementsByTagName(tagName);
        if (list.getLength() == 0) {
            return null;
        }
        Node n = list.item(0);
        String t = n.getTextContent();
        return t == null ? null : t;
    }

    record PomModel(Map<String, String> properties, List<PomDependency> dependencies) {
    }

    record PomDependency(String groupId, String artifactId, String version) {
    }
}
