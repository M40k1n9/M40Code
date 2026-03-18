package m40code.engine.chanzi;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
public class ChanziRuleRunner {

    private static final String DEFAULT_BUILTIN_RULES_PATTERN = "classpath*:chanzi_rules/*.cypher";

    public List<RuleItem> loadBuiltinRules() {
        return loadRulesFromClasspath(DEFAULT_BUILTIN_RULES_PATTERN);
    }

    public List<RuleItem> loadRulesFromDir(Path rulesDir) {
        if (rulesDir == null || !Files.exists(rulesDir)) {
            return List.of();
        }

        try {
            return Files.list(rulesDir)
                .filter(p -> p.getFileName().toString().endsWith(".cypher"))
                .sorted()
                .map(p -> {
                    try {
                        return new RuleItem(p.getFileName().toString(), p.toString(), readRuleText(p));
                    } catch (IOException e) {
                        log.warn("Read rule {} failed: {}", p, e.getMessage());
                        return null;
                    }
                })
                .filter(r -> r != null)
                .collect(Collectors.toList());
        } catch (IOException e) {
            log.warn("List rules failed: {}", e.getMessage());
            return List.of();
        }
    }

    public List<RuleItem> loadRules(Path externalRulesDir) {
        java.util.Map<String, RuleItem> merged = new java.util.LinkedHashMap<>();

        int builtinDup = 0;
        for (RuleItem rule : loadBuiltinRules()) {
            if (rule == null || rule.name() == null) {
                continue;
            }
            RuleItem existing = merged.putIfAbsent(rule.name(), rule);
            if (existing != null) {
                builtinDup++;
            }
        }
        if (builtinDup > 0) {
            log.warn("Duplicate builtin rules ignored: {}", builtinDup);
        }

        int overridden = 0;
        int externalDup = 0;
        for (RuleItem rule : loadRulesFromDir(externalRulesDir)) {
            if (rule == null || rule.name() == null) {
                continue;
            }
            boolean existed = merged.containsKey(rule.name());
            RuleItem prev = merged.put(rule.name(), rule);
            if (existed) {
                if (prev != null && prev.source() != null && prev.source().equals(rule.source())) {
                    externalDup++;
                } else {
                    overridden++;
                }
            }
        }
        if (overridden > 0) {
            log.info("External rules overridden builtin rules: {}", overridden);
        }
        if (externalDup > 0) {
            log.warn("Duplicate external rules overwritten: {}", externalDup);
        }

        return java.util.List.copyOf(merged.values());
    }

    public List<RuleItem> loadRules(List<RuleDir> ruleDirs) {
        if (ruleDirs == null || ruleDirs.isEmpty()) {
            return List.of();
        }

        List<RuleItem> out = new ArrayList<>();
        for (RuleDir dir : ruleDirs) {
            if (dir == null || dir.dir() == null) {
                continue;
            }
            String prefix = dir.ruleSet() == null || dir.ruleSet().isBlank() ? "rules" : dir.ruleSet().trim();

            for (RuleItem rule : loadRulesFromDir(dir.dir())) {
                if (rule == null || rule.name() == null) {
                    continue;
                }
                String name = "[" + prefix + "] " + rule.name();
                out.add(new RuleItem(name, rule.source(), rule.cypher()));
            }
        }
        return out;
    }

    public record RuleDir(String ruleSet, Path dir) {
    }

    static List<RuleItem> loadRulesFromClasspath(String pattern) {
        org.springframework.core.io.support.PathMatchingResourcePatternResolver resolver = new org.springframework.core.io.support.PathMatchingResourcePatternResolver();
        try {
            org.springframework.core.io.Resource[] resources = resolver.getResources(pattern);
            if (resources == null || resources.length == 0) {
                return List.of();
            }

            return java.util.Arrays.stream(resources)
                .filter(org.springframework.core.io.Resource::isReadable)
                .sorted(java.util.Comparator.comparing(r -> r.getFilename() == null ? "" : r.getFilename()))
                .map(r -> {
                    try {
                        String name = r.getFilename() == null ? r.getDescription() : r.getFilename();
                        String cypher;
                        try (InputStream in = r.getInputStream()) {
                            cypher = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        }
                        return new RuleItem(name, r.getDescription(), cypher);
                    } catch (Exception e) {
                        log.warn("Read builtin rule {} failed: {}", r.getDescription(), e.getMessage());
                        return null;
                    }
                })
                .filter(r -> r != null)
                .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("List builtin rules failed: {}", e.getMessage());
            return List.of();
        }
    }

    public static String readRuleText(Path ruleFile) throws IOException {
        return Files.readString(ruleFile, StandardCharsets.UTF_8);
    }

    public record RuleItem(String name, String source, String cypher) {}
}
