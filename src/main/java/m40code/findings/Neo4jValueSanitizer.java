package m40code.findings;

import org.neo4j.graphdb.Node;
import org.neo4j.graphdb.Path;
import org.neo4j.graphdb.Relationship;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Neo4jValueSanitizer {

    private static final int DEFAULT_MAX_PATH_NODES = 60;

    public static Object sanitize(Object v) {
        return sanitize(v, DEFAULT_MAX_PATH_NODES);
    }

    public static Object sanitize(Object v, int maxPathNodes) {
        if (v == null) {
            return null;
        }

        if (v instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                out.put(String.valueOf(e.getKey()), sanitize(e.getValue(), maxPathNodes));
            }
            return out;
        }

        if (v instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object o : list) {
                out.add(sanitize(o, maxPathNodes));
            }
            return out;
        }

        if (v instanceof Node node) {
            return summarizeNode(node);
        }

        if (v instanceof Relationship rel) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("type", rel.getType().name());
            out.put("properties", new LinkedHashMap<>(rel.getAllProperties()));
            return out;
        }

        if (v instanceof Path path) {
            return summarizePath(path, maxPathNodes);
        }

        if (v instanceof CharSequence || v instanceof Number || v instanceof Boolean) {
            return v;
        }

        return String.valueOf(v);
    }

    public static Map<String, Object> summarizeNode(Node node) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("elementId", node.getElementId());
        List<String> labels = new ArrayList<>();
        node.getLabels().forEach(l -> labels.add(l.name()));
        out.put("labels", labels);
        out.put("properties", new LinkedHashMap<>(node.getAllProperties()));
        return out;
    }

    public static Map<String, Object> summarizePath(Path path, int maxNodes) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("length", path.length());
        out.put("start", summarizeNode(path.startNode()));
        out.put("end", summarizeNode(path.endNode()));

        int limit = Math.max(0, maxNodes);
        List<Object> nodes = new ArrayList<>();
        int i = 0;
        for (Node n : path.nodes()) {
            if (i >= limit) {
                break;
            }
            nodes.add(summarizeNode(n));
            i++;
        }
        out.put("nodes", nodes);
        return out;
    }
}
