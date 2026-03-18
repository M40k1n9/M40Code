package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChanziSchemaGapAnalyzerTest {

    @Test
    void analyze_marksMissingLabelAndWherePropAsP0_andReturnPropAsP1() {
        ChanziRuleRunner.RuleItem r = new ChanziRuleRunner.RuleItem(
            "r.cypher",
            "mem",
            "MATCH (a:MissingLabel)-[:MISSING_REL]->(b:CallArg) WHERE a.missingWhereProp = 1 RETURN b.missingReturnProp AS x"
        );

        ChanziRuleContractExtractor.Contract c = new ChanziRuleContractExtractor().extract(List.of(r));
        ChanziSchemaGapAnalyzer.ProvidedSchema provided = ChanziSchemaGapAnalyzer.ProvidedSchema.fromGraphSchema();
        ChanziSchemaGapAnalyzer.GapReport report = new ChanziSchemaGapAnalyzer().analyze(List.of(r), c, provided);

        assertTrue(report.p0().stream().anyMatch(g -> g.key().equals("Label:MissingLabel")));
        assertTrue(report.p0().stream().anyMatch(g -> g.key().equals("Rel:MISSING_REL")));
        assertTrue(report.p0().stream().anyMatch(g -> g.key().equals("Prop:missingWhereProp")));
        assertTrue(report.p1().stream().anyMatch(g -> g.key().equals("Prop:missingReturnProp")));
    }
}
