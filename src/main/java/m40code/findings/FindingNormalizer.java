package m40code.findings;

import m40code.engine.chanzi.ChanziVulnerability;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FindingNormalizer {

    public static List<Finding> fromChanzi(List<ChanziVulnerability> vulnerabilities) {
        if (vulnerabilities == null || vulnerabilities.isEmpty()) {
            return List.of();
        }

        List<Finding> out = new ArrayList<>();
        for (ChanziVulnerability v : vulnerabilities) {
            if (v == null) {
                continue;
            }

            String ruleName = v.getRuleName();
            List<Map<String, Object>> rows = v.getRows();
            String error = v.getError();

            if (rows == null || rows.isEmpty()) {
                if (error != null) {
                    Map<String, Object> evidence = new LinkedHashMap<>();
                    evidence.put("error", error);
                    out.add(new Finding(
                        UUID.randomUUID().toString(),
                        "CHANZI",
                        "chanzi.rule.error",
                        "ERROR",
                        ruleName,
                        "Chanzi rule execution failed",
                        null,
                        evidence,
                        Map.of()
                    ));
                }
                continue;
            }

            for (Map<String, Object> row : rows) {
                Map<String, Object> raw = sanitizeRow(row);
                Map<String, Object> evidence = new LinkedHashMap<>();
                evidence.put("ruleSource", v.getRuleSource());
                evidence.put("rowKeys", row == null ? List.of() : row.keySet().stream().map(String::valueOf).toList());

                FindingLocation location = extractLocationFromRow(raw);
                String type = inferType(ruleName);
                String level = inferLevel(type);
                String message = ruleName;

                out.add(new Finding(
                    UUID.randomUUID().toString(),
                    "CHANZI",
                    type,
                    level,
                    ruleName,
                    message,
                    location,
                    evidence,
                    raw
                ));
            }
        }
        return out;
    }

    public static Map<String, Object> buildMeta(String target, List<String> engines) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("target", target);
        meta.put("engines", engines);
        meta.put("generatedAt", Instant.now().toString());
        meta.put("schemaVersion", 1);
        return meta;
    }

    private static String inferType(String ruleName) {
        if (ruleName == null) {
            return "chanzi.rule";
        }
        int idx = ruleName.indexOf('_');
        if (idx > 0) {
            return "chanzi." + ruleName.substring(0, idx);
        }
        return "chanzi.rule";
    }

    private static String inferLevel(String type) {
        if (type == null) {
            return "MEDIUM";
        }
        if (type.contains("secret") || type.contains("cmd") || type.contains("codei") || type.contains("deserialization")) {
            return "HIGH";
        }
        if (type.contains("misconfig")) {
            return "MEDIUM";
        }
        return "MEDIUM";
    }

    private static Map<String, Object> sanitizeRow(Map<String, Object> row) {
        if (row == null || row.isEmpty()) {
            return Map.of();
        }
        return row;
    }

    private static FindingLocation extractLocationFromRow(Map<String, Object> row) {
        if (row == null || row.isEmpty()) {
            return null;
        }

        Object path = row.get("path");
        if (path instanceof Map<?, ?> m) {
            Object end = m.get("end");
            FindingLocation loc = extractLocationFromNodeSummary(end);
            if (loc != null) {
                return loc;
            }

            Object start = m.get("start");
            loc = extractLocationFromNodeSummary(start);
            if (loc != null) {
                return loc;
            }
        }

        for (String k : List.of("sinkNode", "sourceNode")) {
            FindingLocation loc = extractLocationFromNodeSummary(row.get(k));
            if (loc != null) {
                return loc;
            }
        }

        return null;
    }

    private static FindingLocation extractLocationFromNodeSummary(Object nodeSummary) {
        if (!(nodeSummary instanceof Map<?, ?> m)) {
            return null;
        }
        Object propsObj = m.get("properties");
        if (!(propsObj instanceof Map<?, ?> props)) {
            return null;
        }

        Object filePath = props.get("filePath");
        Object line = props.get("startLineNumber");
        if (filePath == null) {
            return null;
        }

        int startLine = 0;
        if (line instanceof Number n) {
            startLine = n.intValue();
        } else if (line instanceof String s) {
            try {
                startLine = Integer.parseInt(s);
            } catch (Exception ignore) {
            }
        }

        return new FindingLocation(String.valueOf(filePath), startLine);
    }
}
