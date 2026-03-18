package m40code.engine.chanzi.builders;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.neo4j.graphdb.GraphDatabaseService;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.ChanziGraphManager;
import m40code.engine.chanzi.ChanziProjectScanner;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChanziXmlGraphBuilderTest {

    @TempDir
    Path tempDir;

    @Test
    void buildXml_createsXmlElementNodesForNameValue() throws Exception {
        Path project = tempDir.resolve("proj");
        Path res = project.resolve("src/main/resources");
        Files.createDirectories(res);

        Path xml = res.resolve("spring.xml");
        Files.writeString(xml, "<beans>\n<property name=\"password\" value=\"Root@6789\"/>\n</beans>");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.xmlFiles().size());

        Path dbDir = tempDir.resolve("neo4j");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziXmlGraphBuilder builder = new ChanziXmlGraphBuilder();
                builder.buildXml(tx, scan.xmlFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:XmlElement) WHERE toLower(n.name) ENDS WITH 'password' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertEquals(1L, c);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildXml_buildsMybatisXmlUnsafeArgHints() throws Exception {
        Path project = tempDir.resolve("proj2");
        Path res = project.resolve("src/main/resources");
        Files.createDirectories(res);

        Path xml = res.resolve("Mapper.xml");
        Files.writeString(xml, "<mapper namespace=\"demo.UserMapper\">\n<select id=\"q\">SELECT * FROM t WHERE id=${id}</select>\n</mapper>");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.xmlFiles().size());

        Path dbDir = tempDir.resolve("neo4j2");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziXmlGraphBuilder builder = new ChanziXmlGraphBuilder();
                var hints = builder.buildXml(tx, scan.xmlFiles());
                tx.commit();

                assertTrue(hints.methodArgLabels.containsKey("UserMapper"));
                assertTrue(hints.methodArgLabels.get("UserMapper").containsKey("q"));
                assertTrue(hints.methodArgLabels.get("UserMapper").get("q").contains("MybatisXmlUnsafeArg"));
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildXml_setsQNameAndInnerText_onXmlElementNodes() throws Exception {
        Path project = tempDir.resolve("proj3");
        Path res = project.resolve("src/main/resources");
        Files.createDirectories(res);

        Path xml = res.resolve("druid.xml");
        Files.writeString(
            xml,
            "<beans>\n" +
                "  <bean class=\"com.alibaba.druid.support.http.StatViewServlet\"/>\n" +
                "  <property name=\"password\" value=\"root\"/>\n" +
                "</beans>"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.xmlFiles().size());

        Path dbDir = tempDir.resolve("neo4j3");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziXmlGraphBuilder builder = new ChanziXmlGraphBuilder();
                builder.buildXml(tx, scan.xmlFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:XmlElement) WHERE toLower(n.qName) ENDS WITH 'password' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertEquals(1L, c);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:XmlElement) WHERE n.innerText = 'com.alibaba.druid.support.http.StatViewServlet' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertEquals(1L, c);
            }
        } finally {
            gm.close();
        }
    }
}
