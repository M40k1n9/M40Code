package m40code.engine.chanzi.builders;

import org.neo4j.graphdb.Label;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.ChanziProjectScanner;
import m40code.engine.chanzi.graph.GraphSchema;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

public class ChanziConfigGraphBuilder {

    public int buildProperties(Transaction tx, List<ChanziProjectScanner.SourceFile> files) {
        if (files == null || files.isEmpty()) {
            return 0;
        }

        int created = 0;
        for (ChanziProjectScanner.SourceFile f : files) {
            byte[] bytes = f.readBytes();
            if (bytes == null || bytes.length == 0) {
                continue;
            }

            Map<String, Integer> lineNumbers = findLineNumbersForProperties(bytes);
            Properties props = new Properties();
            try {
                props.load(new ByteArrayInputStream(bytes));
            } catch (Exception ignore) {
                continue;
            }

            for (Map.Entry<Object, Object> e : props.entrySet()) {
                String key = String.valueOf(e.getKey());
                String value = String.valueOf(e.getValue());
                var node = tx.createNode(Label.label(GraphSchema.Labels.PROPERTIES_KV));
                node.setProperty(GraphSchema.Props.NAME, key);
                node.setProperty(GraphSchema.Props.VALUE, value);
                node.setProperty(GraphSchema.Props.FILE_PATH, f.getDisplayPath());
                node.setProperty(GraphSchema.Props.FILE_NAME, f.getFileName());
                Integer ln = lineNumbers.get(key);
                node.setProperty(GraphSchema.Props.START_LINE_NUMBER, ln == null ? 0 : ln);
                created++;
            }
        }

        return created;
    }

    public int buildYaml(Transaction tx, List<ChanziProjectScanner.SourceFile> files) {
        if (files == null || files.isEmpty()) {
            return 0;
        }

        int created = 0;
        for (ChanziProjectScanner.SourceFile f : files) {
            byte[] bytes = f.readBytes();
            if (bytes == null || bytes.length == 0) {
                continue;
            }

            String content = new String(bytes, StandardCharsets.UTF_8);
            Map<String, Integer> lineNumbers = findLineNumbersForYaml(content);

            Object root;
            try {
                org.yaml.snakeyaml.Yaml yaml = new org.yaml.snakeyaml.Yaml();
                root = yaml.load(content);
            } catch (Exception ignore) {
                continue;
            }

            Map<String, String> flat = flattenYaml(root);
            for (Map.Entry<String, String> e : flat.entrySet()) {
                var node = tx.createNode(Label.label(GraphSchema.Labels.YAML_KV));
                node.setProperty(GraphSchema.Props.NAME, e.getKey());
                node.setProperty(GraphSchema.Props.VALUE, e.getValue());
                node.setProperty(GraphSchema.Props.FILE_PATH, f.getDisplayPath());
                node.setProperty(GraphSchema.Props.FILE_NAME, f.getFileName());
                Integer ln = lineNumbers.get(e.getKey());
                node.setProperty(GraphSchema.Props.START_LINE_NUMBER, ln == null ? 0 : ln);
                created++;
            }
        }

        return created;
    }

    static Map<String, String> flattenYaml(Object root) {
        if (root == null) {
            return Map.of();
        }

        Map<String, String> out = new LinkedHashMap<>();
        ArrayDeque<Item> stack = new ArrayDeque<>();
        stack.push(new Item("", root));

        while (!stack.isEmpty()) {
            Item it = stack.pop();
            String prefix = it.keyPrefix;
            Object value = it.value;

            if (value instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    String k = String.valueOf(e.getKey());
                    String next = prefix.isEmpty() ? k : prefix + "." + k;
                    stack.push(new Item(next, e.getValue()));
                }
                continue;
            }

            if (value instanceof List<?> list) {
                out.put(prefix, joinList(list));
                continue;
            }

            out.put(prefix, value == null ? "" : String.valueOf(value));
        }

        out.remove("");
        return out;
    }

    private static String joinList(List<?> list) {
        List<String> parts = new ArrayList<>();
        for (Object o : list) {
            parts.add(o == null ? "" : String.valueOf(o));
        }
        return String.join(",", parts);
    }

    private record Item(String keyPrefix, Object value) {
    }

    private static Map<String, Integer> findLineNumbersForProperties(byte[] bytes) {
        String text;
        try {
            text = new String(bytes, StandardCharsets.ISO_8859_1);
        } catch (Exception e) {
            return Map.of();
        }

        Map<String, Integer> out = new LinkedHashMap<>();
        String[] lines = text.split("\\R", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) {
                continue;
            }

            int eq = line.indexOf('=');
            int colon = line.indexOf(':');
            int sep;
            if (eq < 0) {
                sep = colon;
            } else if (colon < 0) {
                sep = eq;
            } else {
                sep = Math.min(eq, colon);
            }

            if (sep <= 0) {
                continue;
            }

            String key = line.substring(0, sep).trim();
            out.putIfAbsent(key, i + 1);
        }
        return out;
    }

    private static Map<String, Integer> findLineNumbersForYaml(String content) {
        if (content == null || content.isBlank()) {
            return Map.of();
        }

        Map<String, Integer> out = new LinkedHashMap<>();
        ArrayDeque<YamlFrame> stack = new ArrayDeque<>();
        String[] lines = content.split("\\R", -1);

        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i];
            String line = stripYamlComment(raw);
            if (line.isBlank()) {
                continue;
            }

            int indent = countLeadingSpaces(line);
            while (!stack.isEmpty() && stack.peek().indent >= indent) {
                stack.pop();
            }

            String trimmed = line.trim();
            int idx = trimmed.indexOf(':');
            if (idx <= 0) {
                continue;
            }

            String key = trimmed.substring(0, idx).trim();
            String value = trimmed.substring(idx + 1).trim();

            if (value.isEmpty()) {
                stack.push(new YamlFrame(indent, key));
                continue;
            }

            String dotted = dottedKey(stack, key);
            out.putIfAbsent(dotted, i + 1);
        }

        return out;
    }

    private static String dottedKey(ArrayDeque<YamlFrame> stack, String leafKey) {
        if (stack.isEmpty()) {
            return leafKey;
        }

        List<String> parts = new ArrayList<>();
        for (YamlFrame f : stack) {
            parts.add(0, f.key);
        }
        parts.add(leafKey);
        return String.join(".", parts);
    }

    private static int countLeadingSpaces(String s) {
        int n = 0;
        while (n < s.length() && s.charAt(n) == ' ') {
            n++;
        }
        return n;
    }

    private static String stripYamlComment(String line) {
        int idx = line.indexOf('#');
        if (idx < 0) {
            return line;
        }

        String head = line.substring(0, idx);
        return head;
    }

    private record YamlFrame(int indent, String key) {
    }
}
