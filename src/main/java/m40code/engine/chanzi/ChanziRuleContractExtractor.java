package m40code.engine.chanzi;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChanziRuleContractExtractor {

    private static final Pattern LABEL_PATTERN = Pattern.compile("(?<!\\[:)(?<!:)\\:([A-Za-z_][A-Za-z0-9_]*)");
    private static final Pattern REL_PATTERN = Pattern.compile("\\[:([A-Za-z_][A-Za-z0-9_]*)\\]");
    private static final Pattern PROP_PATTERN = Pattern.compile("\\b([A-Za-z_][A-Za-z0-9_]*)\\.([A-Za-z_][A-Za-z0-9_]*)");
    private static final Pattern BACKTICK_PROP_PATTERN = Pattern.compile("\\b([A-Za-z_][A-Za-z0-9_]*)\\.\\`([^\\`]+)\\`");

    public Contract extract(List<ChanziRuleRunner.RuleItem> rules) {
        Set<String> labels = new LinkedHashSet<>();
        Set<String> rels = new LinkedHashSet<>();
        Set<String> props = new LinkedHashSet<>();

        if (rules == null || rules.isEmpty()) {
            return new Contract(labels, rels, props);
        }

        for (ChanziRuleRunner.RuleItem rule : rules) {
            if (rule == null) {
                continue;
            }
            String cypher = rule.cypher();
            if (cypher == null || cypher.isBlank()) {
                continue;
            }

            String normalized = stripCommentsAndStrings(cypher);

            Matcher lm = LABEL_PATTERN.matcher(normalized);
            while (lm.find()) {
                String label = lm.group(1);
                if (label != null && !label.isBlank() && !normalized.contains("[:" + label + "]")) {
                    labels.add(label);
                }
            }

            Matcher rm = REL_PATTERN.matcher(normalized);
            while (rm.find()) {
                rels.add(rm.group(1));
            }

            Matcher pm = PROP_PATTERN.matcher(normalized);
            while (pm.find()) {
                props.add(pm.group(2));
            }

            Matcher bpm = BACKTICK_PROP_PATTERN.matcher(normalized);
            while (bpm.find()) {
                String p = bpm.group(2);
                if (p != null && !p.isBlank()) {
                    props.add(p);
                }
            }
        }

        return new Contract(labels, rels, props);
    }

    private static String stripCommentsAndStrings(String cypher) {
        if (cypher == null || cypher.isEmpty()) {
            return "";
        }

        String s = cypher;
        s = s.replaceAll("(?s)/\\*.*?\\*/", " ");
        s = s.replaceAll("(?m)//.*$", " ");

        s = s.replaceAll("'(?:\\\\.|[^'\\\\])*'", " '' ");
        s = s.replaceAll("\"(?:\\\\.|[^\"\\\\])*\"", " \"\" ");

        return s;
    }

    public record Contract(Set<String> labels, Set<String> relationshipTypes, Set<String> properties) {
    }
}
