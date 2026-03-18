package m40code.engine.chanzi.builders;

import org.junit.jupiter.api.Test;
import m40code.engine.chanzi.ChanziProjectScanner;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Chunk4ConfigAndPomParsingTest {

    @Test
    void flattenYaml_producesDottedKeys() {
        String yml = "management:\n  endpoints:\n    web:\n      exposure:\n        include: '*'\n";
        Object root = new org.yaml.snakeyaml.Yaml().load(yml);

        Map<String, String> flat = ChanziConfigGraphBuilder.flattenYaml(root);
        assertEquals("*", flat.get("management.endpoints.web.exposure.include"));
    }

    @Test
    void pomParsing_resolvesPropertyVersionAndNormalizesForCompare() {
        String pom = "<project>\n" +
            "  <modelVersion>4.0.0</modelVersion>\n" +
            "  <properties>\n" +
            "    <fastjson.version>1.2.82</fastjson.version>\n" +
            "  </properties>\n" +
            "  <dependencies>\n" +
            "    <dependency>\n" +
            "      <groupId>com.alibaba</groupId>\n" +
            "      <artifactId>fastjson</artifactId>\n" +
            "      <version>${fastjson.version}</version>\n" +
            "    </dependency>\n" +
            "  </dependencies>\n" +
            "</project>";

        var model = ChanziPomGraphBuilder.parsePom(pom.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertNotNull(model);

        String resolved = ChanziPomGraphBuilder.resolveVersion("${fastjson.version}", model.properties());
        assertEquals("1.2.82", resolved);

        String norm = ChanziPomGraphBuilder.normalizeVersionForCompare(resolved);
        assertEquals("0001.0002.0082", norm);
    }

    @Test
    void projectScanner_scansJarForConfigAndPom() throws Exception {
        Path jar = Files.createTempFile("chanzi-scan", ".jar");
        try (java.util.jar.JarOutputStream jos = new java.util.jar.JarOutputStream(Files.newOutputStream(jar))) {
            jos.putNextEntry(new java.util.jar.JarEntry("application.yml"));
            jos.write("a: 1\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jos.closeEntry();

            jos.putNextEntry(new java.util.jar.JarEntry("META-INF/maven/x/y/pom.xml"));
            jos.write("<project><modelVersion>4.0.0</modelVersion></project>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jos.closeEntry();
        }

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var res = scanner.scan(jar.toString());

        assertEquals(1, res.yamlFiles().size());
        assertEquals(1, res.pomFiles().size());
        assertEquals(0, res.javaFiles().size());
        assertEquals(0, res.xmlFiles().size());
        assertEquals(0, res.jspFiles().size());
        assertEquals(0, res.gradleFiles().size());
    }
}
