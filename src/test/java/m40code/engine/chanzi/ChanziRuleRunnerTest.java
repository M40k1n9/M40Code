package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChanziRuleRunnerTest {

    @TempDir
    Path tempDir;

    @Test
    void loadRulesFromDir_loadsCypherFilesSortedWithContent() throws IOException {
        Path b = tempDir.resolve("b.cypher");
        Path a = tempDir.resolve("a.cypher");
        Files.writeString(b, "RETURN 2 as x");
        Files.writeString(a, "RETURN 1 as x");

        ChanziRuleRunner runner = new ChanziRuleRunner();
        List<ChanziRuleRunner.RuleItem> rules = runner.loadRulesFromDir(tempDir);

        assertEquals(2, rules.size());
        assertEquals("a.cypher", rules.get(0).name());
        assertEquals("RETURN 1 as x", rules.get(0).cypher());
        assertEquals("b.cypher", rules.get(1).name());
        assertEquals("RETURN 2 as x", rules.get(1).cypher());

        assertNotNull(rules.get(0).source());
        assertNotNull(rules.get(1).source());
    }

    @Test
    void readRuleText_readsUtf8File() throws IOException {
        Path rule = tempDir.resolve("r.cypher");
        Files.writeString(rule, "MATCH (n) RETURN n");

        assertEquals("MATCH (n) RETURN n", ChanziRuleRunner.readRuleText(rule));
    }

    @Test
    void loadBuiltinRules_findsClasspathRules() {
        ChanziRuleRunner runner = new ChanziRuleRunner();
        List<ChanziRuleRunner.RuleItem> rules = runner.loadBuiltinRules();

        assertFalse(rules.isEmpty());
        assertTrue(rules.stream().anyMatch(r -> "00_smoke.cypher".equals(r.name())));
    }

    @Test
    void loadRules_externalOverridesBuiltinOnNameConflict() throws IOException {
        Path override = tempDir.resolve("00_smoke.cypher");
        Files.writeString(override, "RETURN 2 AS ok");

        ChanziRuleRunner runner = new ChanziRuleRunner();
        List<ChanziRuleRunner.RuleItem> rules = runner.loadRules(tempDir);

        List<ChanziRuleRunner.RuleItem> smokeRules = rules.stream()
            .filter(r -> "00_smoke.cypher".equals(r.name()))
            .toList();
        assertEquals(1, smokeRules.size());
        assertEquals("RETURN 2 AS ok", smokeRules.get(0).cypher());
    }

    @Test
    void loadRules_multipleDirs_keepsDuplicateNamesByPrefixing() throws IOException {
        Path dir1 = tempDir.resolve("d1");
        Path dir2 = tempDir.resolve("d2");
        Files.createDirectories(dir1);
        Files.createDirectories(dir2);

        Files.writeString(dir1.resolve("a.cypher"), "RETURN 1 AS x");
        Files.writeString(dir2.resolve("a.cypher"), "RETURN 2 AS x");

        ChanziRuleRunner runner = new ChanziRuleRunner();
        List<ChanziRuleRunner.RuleItem> rules = runner.loadRules(
            List.of(
                new ChanziRuleRunner.RuleDir("legacy", dir1),
                new ChanziRuleRunner.RuleDir("chanzi", dir2)
            )
        );

        assertEquals(2, rules.size());
        assertTrue(rules.stream().anyMatch(r -> "[legacy] a.cypher".equals(r.name())));
        assertTrue(rules.stream().anyMatch(r -> "[chanzi] a.cypher".equals(r.name())));
    }

    @Test
    void extractContract_collectsLabelsPropsRels() throws IOException {
        Path dir = tempDir.resolve("rules");
        Files.createDirectories(dir);

        Files.writeString(dir.resolve("r.cypher"), "MATCH (a:CallArg)-[:FLOW]->(b:MethodArg) WHERE a.selectors IS NOT NULL RETURN b.method AS m");

        ChanziRuleRunner runner = new ChanziRuleRunner();
        List<ChanziRuleRunner.RuleItem> rules = runner.loadRulesFromDir(dir);
        assertEquals(1, rules.size());

        ChanziRuleContractExtractor.Contract c = new ChanziRuleContractExtractor().extract(rules);

        assertTrue(c.labels().contains("CallArg"));
        assertTrue(c.labels().contains("MethodArg"));
        assertTrue(c.relationshipTypes().contains("FLOW"));
        assertTrue(c.properties().contains("selectors"));
        assertTrue(c.properties().contains("method"));
    }
}
