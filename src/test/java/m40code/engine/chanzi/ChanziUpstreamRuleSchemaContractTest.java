package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ChanziUpstreamRuleSchemaContractTest {

    @Test
    void upstreamRules_haveNoP0SchemaGaps_vsGraphSchemaProvidedSet() {
        Path upstream = Path.of("..", "chanzi-2026_1_0-ob_jar", "com", "chanzi", "rules");
        Assumptions.assumeTrue(Files.isDirectory(upstream));

        ChanziRuleRunner runner = new ChanziRuleRunner();
        List<ChanziRuleRunner.RuleItem> rules = runner.loadRulesFromDir(upstream);
        assertFalse(rules.isEmpty());

        ChanziRuleContractExtractor.Contract contract = new ChanziRuleContractExtractor().extract(rules);
        ChanziSchemaGapAnalyzer.ProvidedSchema provided = ChanziSchemaGapAnalyzer.ProvidedSchema.fromGraphSchema();
        ChanziSchemaGapAnalyzer.GapReport report = new ChanziSchemaGapAnalyzer().analyze(rules, contract, provided);

        String p0 = report.p0().stream().map(ChanziSchemaGapAnalyzer.Gap::key).collect(Collectors.joining(", "));
        assertTrue(report.p0().isEmpty(), p0);
    }
}
