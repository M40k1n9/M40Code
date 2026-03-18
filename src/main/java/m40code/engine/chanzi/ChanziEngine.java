package m40code.engine.chanzi;

import lombok.extern.slf4j.Slf4j;
import org.neo4j.graphdb.GraphDatabaseService;
import org.neo4j.graphdb.Result;
import org.neo4j.graphdb.Transaction;
import m40code.config.GlobalConfiguration;
import m40code.findings.Neo4jValueSanitizer;
import m40code.engine.chanzi.builders.ChanziConfigGraphBuilder;
import m40code.engine.chanzi.builders.ChanziJspGraphBuilder;
import m40code.engine.chanzi.builders.ChanziJavaGraphBuilder;
import m40code.engine.chanzi.builders.ChanziPomGraphBuilder;
import m40code.engine.chanzi.builders.ChanziXmlGraphBuilder;

import java.nio.file.Path;
import java.util.List;

@Slf4j
public class ChanziEngine {

    private final ChanziGraphManager graphManager;
    private final ChanziRuleRunner ruleRunner;
    private final ChanziProjectScanner projectScanner;
    private final ChanziConfigGraphBuilder configGraphBuilder;
    private final ChanziPomGraphBuilder pomGraphBuilder;
    private final ChanziJavaGraphBuilder javaGraphBuilder;
    private final ChanziXmlGraphBuilder xmlGraphBuilder;
    private final ChanziJspGraphBuilder jspGraphBuilder;
    private final m40code.engine.chanzi.builders.ChanziGradleGraphBuilder gradleGraphBuilder;

    public ChanziEngine() {
        this.graphManager = new ChanziGraphManager();
        this.ruleRunner = new ChanziRuleRunner();
        this.projectScanner = new ChanziProjectScanner();
        this.configGraphBuilder = new ChanziConfigGraphBuilder();
        this.pomGraphBuilder = new ChanziPomGraphBuilder();
        this.javaGraphBuilder = new ChanziJavaGraphBuilder();
        this.xmlGraphBuilder = new ChanziXmlGraphBuilder();
        this.jspGraphBuilder = new ChanziJspGraphBuilder();
        this.gradleGraphBuilder = new m40code.engine.chanzi.builders.ChanziGradleGraphBuilder();
    }

    public void run() {
        List<ChanziVulnerability> vulnerabilities = runAndCollect(
            GlobalConfiguration.M40_CHANZI_MAX_RULES,
            GlobalConfiguration.M40_CHANZI_MAX_ROWS_PER_RULE
        );

        int rules = vulnerabilities.size();
        int errors = 0;
        long rows = 0;
        for (ChanziVulnerability v : vulnerabilities) {
            if (v.getError() != null) {
                errors++;
            }
            if (v.getRows() != null) {
                rows += v.getRows().size();
            }
        }

        log.info("ChanziEngine run finished: rules={}, rows={}, errors={}", rules, rows, errors);
    }

    public List<ChanziVulnerability> runAndCollect(int maxRules, int maxRowsPerRule) {
        Path dbDir = Path.of(GlobalConfiguration.OUTPUT_DIRECTORY, GlobalConfiguration.M40_NEO4J_CHANZI_DIRECTORY).toAbsolutePath();
        GraphDatabaseService db = graphManager.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                tx.execute("CREATE (n:StartupMarker {ts: timestamp()})");
                tx.commit();
            }

            buildProjectGraph(db);

            java.util.List<ChanziRuleRunner.RuleDir> ruleDirs = resolveRuleDirs();
            List<ChanziRuleRunner.RuleItem> rules = ruleRunner.loadRules(ruleDirs);
            log.info("Loaded {} chanzi rules ({} dirs)", rules.size(), ruleDirs.size());

            List<ChanziVulnerability> vulnerabilities = new java.util.ArrayList<>();
            int ruleLimit = maxRules <= 0 ? rules.size() : Math.min(rules.size(), maxRules);
            int rowLimit = Math.max(0, maxRowsPerRule);

            for (int i = 0; i < rules.size() && i < ruleLimit; i++) {
                ChanziRuleRunner.RuleItem rule = rules.get(i);
                List<java.util.Map<String, Object>> rows = new java.util.ArrayList<>();
                String error = null;

                try (Transaction tx = db.beginTx()) {
                    Result r = tx.execute(rule.cypher());
                    while (r.hasNext() && rows.size() < rowLimit) {
                        @SuppressWarnings("unchecked")
                        java.util.Map<String, Object> snap = (java.util.Map<String, Object>) Neo4jValueSanitizer.sanitize(r.next());
                        rows.add(snap);
                    }
                    tx.commit();
                } catch (Exception e) {
                    error = e.getMessage();
                    log.warn("Run rule {} failed: {}", rule.name(), error);
                }

                vulnerabilities.add(new ChanziVulnerability(rule.name(), rule.source(), rows, error));

                if (!rows.isEmpty()) {
                    log.info("Chanzi rule matched: {} rows={}", rule.name(), rows.size());
                }
            }

            return vulnerabilities;
        } finally {
            graphManager.close();
        }
    }

    private java.util.List<ChanziRuleRunner.RuleDir> resolveRuleDirs() {
        java.util.List<ChanziRuleRunner.RuleDir> dirs = new java.util.ArrayList<>();

        Path primaryRules = Path.of(GlobalConfiguration.M40_CHANZI_RULES_DIRECTORY).toAbsolutePath();
        dirs.add(new ChanziRuleRunner.RuleDir("m40code", primaryRules));

        String extra = GlobalConfiguration.M40_CHANZI_RULES_DIRECTORIES;
        if (extra != null && !extra.isBlank()) {
            String[] parts = extra.split(";");
            for (String p : parts) {
                if (p == null) {
                    continue;
                }
                String trimmed = p.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }

                Path dir = Path.of(trimmed).toAbsolutePath();
                if (dir.equals(primaryRules)) {
                    continue;
                }
                dirs.add(new ChanziRuleRunner.RuleDir("chanzi", dir));
            }
        }

        return dirs;
    }

    private void buildProjectGraph(GraphDatabaseService db) {
        ChanziProjectScanner.ScanResult scan = projectScanner.scan(GlobalConfiguration.TARGET);

        int propertiesFiles = scan.propertiesFiles().size();
        int yamlFiles = scan.yamlFiles().size();
        int pomFiles = scan.pomFiles().size();
        int javaFiles = scan.javaFiles().size();
        int xmlFiles = scan.xmlFiles().size();
        int jspFiles = scan.jspFiles().size();
        int gradleFiles = scan.gradleFiles().size();
        log.info(
            "ChanziEngine scan target files: properties={}, yaml={}, pom={}, java={}, xml={}, jsp={}, gradle={}",
            propertiesFiles,
            yamlFiles,
            pomFiles,
            javaFiles,
            xmlFiles,
            jspFiles,
            gradleFiles
        );

        try (Transaction tx = db.beginTx()) {
            int created = 0;
            created += configGraphBuilder.buildProperties(tx, scan.propertiesFiles());
            created += configGraphBuilder.buildYaml(tx, scan.yamlFiles());
            created += pomGraphBuilder.buildPom(tx, scan.pomFiles());
            created += gradleGraphBuilder.buildGradle(tx, scan.gradleFiles());
            ChanziXmlGraphBuilder.BuildHints xmlHints = xmlGraphBuilder.buildXml(tx, scan.xmlFiles());

            java.nio.file.Path target = java.nio.file.Path.of(GlobalConfiguration.TARGET);
            java.util.List<m40code.engine.chanzi.ChanziProjectScanner.SourceFile> generatedJspJava = jspGraphBuilder.compileJspToJavaSources(
                java.nio.file.Files.isDirectory(target) ? target : null,
                java.nio.file.Path.of(GlobalConfiguration.OUTPUT_DIRECTORY, "jsp2java")
            );

            java.util.List<m40code.engine.chanzi.ChanziProjectScanner.SourceFile> allJava = new java.util.ArrayList<>();
            allJava.addAll(scan.javaFiles());
            allJava.addAll(generatedJspJava);

            created += javaGraphBuilder.buildJava(tx, allJava, xmlHints);
            tx.commit();
            log.info("ChanziEngine graph build done: createdNodes={}", created);
        } catch (Exception e) {
            log.warn("ChanziEngine graph build failed: {}", e.getMessage());
        }
    }
}
