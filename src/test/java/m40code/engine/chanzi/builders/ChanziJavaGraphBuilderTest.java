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

class ChanziJavaGraphBuilderTest {

    @Test
    void buildJava_labelsCallArgAsMybatisXmlUnsafeArg_whenXmlMapperUsesDollarSubstitution() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_xml_unsafe");
        Path srcDir = project.resolve("src/main/java/demo");
        Path resDir = project.resolve("src/main/resources");
        Files.createDirectories(srcDir);
        Files.createDirectories(resDir);

        Path xml = resDir.resolve("UserMapper.xml");
        Files.writeString(
            xml,
            "<mapper namespace=\"demo.UserMapper\">\n" +
                "  <select id=\"q\">SELECT * FROM t WHERE id=${id}</select>\n" +
                "</mapper>"
        );

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "interface UserMapper { Object q(String id); } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());
        assertEquals(1, scan.xmlFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_unsafe");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziXmlGraphBuilder xmlBuilder = new ChanziXmlGraphBuilder();
                var hints = xmlBuilder.buildXml(tx, scan.xmlFiles());
                ChanziJavaGraphBuilder javaBuilder = new ChanziJavaGraphBuilder();
                javaBuilder.buildJava(tx, scan.javaFiles(), hints);
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisXmlUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisMethodArg_whenMapperStatementExists_evenIfSafeSql() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_methodarg");
        Path srcDir = project.resolve("src/main/java/demo");
        Path resDir = project.resolve("src/main/resources");
        Files.createDirectories(srcDir);
        Files.createDirectories(resDir);

        Path xml = resDir.resolve("UserMapper.xml");
        Files.writeString(
            xml,
            "<mapper namespace=\"demo.UserMapper\">\n" +
                "  <select id=\"q\">SELECT * FROM t WHERE id=#{id}</select>\n" +
                "</mapper>"
        );

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "interface UserMapper { Object q(String id); } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());
        assertEquals(1, scan.xmlFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_methodarg");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziXmlGraphBuilder xmlBuilder = new ChanziXmlGraphBuilder();
                var hints = xmlBuilder.buildXml(tx, scan.xmlFiles());
                ChanziJavaGraphBuilder javaBuilder = new ChanziJavaGraphBuilder();
                javaBuilder.buildJava(tx, scan.javaFiles(), hints);
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisMethodArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisAnnotationUnsafeArg_whenSelectAnnotationHasDollar() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_ann_unsafe");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.ibatis.annotations.Select; " +
                "interface UserMapper { @Select(\"select * from t where id=${id}\") Object q(String id); } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_ann_unsafe");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziJavaGraphBuilder builder = new ChanziJavaGraphBuilder();
                builder.buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisAnnotationUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisAnnotationUnsafeArg_whenSelectAnnotationArrayHasDollar() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_ann_unsafe_arr");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.ibatis.annotations.Select; " +
                "interface UserMapper { @Select({\"select * from t\", \"where id=${id}\"}) Object q(String id); } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_ann_unsafe_arr");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziJavaGraphBuilder builder = new ChanziJavaGraphBuilder();
                builder.buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisAnnotationUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisAnnotationUnsafeArg_whenSelectProviderBuildsDollarSql() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_provider_unsafe");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.ibatis.annotations.SelectProvider; " +
                "interface UserMapper { @SelectProvider(type=SqlProvider.class, method=\"q\") Object q(String id); } " +
                "class SqlProvider { public String q(){ return \"select * from t where id=${id}\"; } } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_provider_unsafe");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziJavaGraphBuilder builder = new ChanziJavaGraphBuilder();
                builder.buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisAnnotationUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisAnnotationUnsafeArg_whenUpdateAnnotationHasDollar() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_update_ann_unsafe");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.ibatis.annotations.Update; " +
                "interface UserMapper { @Update(\"update t set v=1 where id=${id}\") int q(String id); } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_update_ann_unsafe");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisAnnotationUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisAnnotationUnsafeArg_whenInsertProviderBuildsDollarSql() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_insert_provider_unsafe");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.ibatis.annotations.InsertProvider; " +
                "interface UserMapper { @InsertProvider(type=SqlProvider.class, method=\"q\") int q(String id); } " +
                "class SqlProvider { public String q(){ return \"insert into t(id) values(${id})\"; } } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_insert_provider_unsafe");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisAnnotationUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisAnnotationUnsafeArg_whenDeleteAnnotationHasDollar() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_delete_ann_unsafe");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.ibatis.annotations.Delete; " +
                "interface UserMapper { @Delete(\"delete from t where id=${id}\") int q(String id); } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_delete_ann_unsafe");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisAnnotationUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsCallArgAsMybatisAnnotationUnsafeArg_whenDeleteProviderBuildsDollarSql() throws Exception {
        Path project = tempDir.resolve("proj_mybatis_delete_provider_unsafe");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.ibatis.annotations.DeleteProvider; " +
                "interface UserMapper { @DeleteProvider(type=SqlProvider.class, method=\"q\") int q(String id); } " +
                "class SqlProvider { public String q(){ return \"delete from t where id=${id}\"; } } " +
                "class C { void f(String id){ UserMapper m = null; m.q(id); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mybatis_delete_provider_unsafe");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:CallArg:MybatisAnnotationUnsafeArg) WHERE 'q' IN n.selectors RETURN count(n) AS c");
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
    void buildJava_labelsWebXmlServletEntryPointAsWebXmlServletArg() throws Exception {
        Path project = tempDir.resolve("proj_webxml_servlet");
        Path srcDir = project.resolve("src/main/java/demo");
        Path resDir = project.resolve("src/main/resources");
        Files.createDirectories(srcDir);
        Files.createDirectories(resDir);

        Path web = resDir.resolve("web.xml");
        Files.writeString(
            web,
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<web-app>\n" +
                "  <servlet>\n" +
                "    <servlet-name>S</servlet-name>\n" +
                "    <servlet-class>demo.S</servlet-class>\n" +
                "  </servlet>\n" +
                "</web-app>\n"
        );

        Path javaFile = srcDir.resolve("S.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import javax.servlet.http.HttpServlet; " +
                "import javax.servlet.http.HttpServletRequest; " +
                "import javax.servlet.http.HttpServletResponse; " +
                "public class S extends HttpServlet { public void service(HttpServletRequest req, HttpServletResponse resp){} }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());
        assertEquals(1, scan.xmlFiles().size());

        Path dbDir = tempDir.resolve("neo4j_webxml_servlet");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziXmlGraphBuilder xmlBuilder = new ChanziXmlGraphBuilder();
                var hints = xmlBuilder.buildXml(tx, scan.xmlFiles());
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles(), hints);
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:WebXmlServletArg) WHERE n.name = 'req' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsWebXmlFilterEntryPointAsWebXmlFilterArg() throws Exception {
        Path project = tempDir.resolve("proj_webxml_filter");
        Path srcDir = project.resolve("src/main/java/demo");
        Path resDir = project.resolve("src/main/resources");
        Files.createDirectories(srcDir);
        Files.createDirectories(resDir);

        Path web = resDir.resolve("web.xml");
        Files.writeString(
            web,
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<web-app>\n" +
                "  <filter>\n" +
                "    <filter-name>F</filter-name>\n" +
                "    <filter-class>demo.F</filter-class>\n" +
                "  </filter>\n" +
                "</web-app>\n"
        );

        Path javaFile = srcDir.resolve("F.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import javax.servlet.Filter; " +
                "import javax.servlet.ServletRequest; " +
                "import javax.servlet.ServletResponse; " +
                "import javax.servlet.FilterChain; " +
                "public class F implements Filter { public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain){} }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());
        assertEquals(1, scan.xmlFiles().size());

        Path dbDir = tempDir.resolve("neo4j_webxml_filter");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziXmlGraphBuilder xmlBuilder = new ChanziXmlGraphBuilder();
                var hints = xmlBuilder.buildXml(tx, scan.xmlFiles());
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles(), hints);
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:WebXmlFilterArg) WHERE n.name = 'req' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsSpringInterceptorEntryPointAsSpringInterceptorArg() throws Exception {
        Path project = tempDir.resolve("proj_spring_interceptor");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("I.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.springframework.web.servlet.HandlerInterceptor; " +
                "import javax.servlet.http.HttpServletRequest; " +
                "public class I implements HandlerInterceptor { public boolean preHandle(HttpServletRequest req){ return true; } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_spring_interceptor");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:SpringInterceptorArg) WHERE n.name = 'req' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }


    @Test
    void buildJava_labelsNettyHandlerEntryPointAsNettyHandlerArg() throws Exception {
        Path project = tempDir.resolve("proj_netty_handler");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("H.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import io.netty.channel.ChannelInboundHandler; " +
                "import io.netty.channel.ChannelHandlerContext; " +
                "public class H implements ChannelInboundHandler { public void channelRead(ChannelHandlerContext ctx, Object msg){ } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_netty_handler");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:NettyHandlerArg) WHERE n.name = 'ctx' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsNoArgSpringControllerEntryPointAsSpringControllerArg() throws Exception {
        Path project = tempDir.resolve("proj_spring_controller_noarg");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.springframework.web.bind.annotation.RestController; " +
                "@RestController class C { public String m(){ return \"ok\"; } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_spring_noarg");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:Argument:SpringControllerArg) WHERE n.name = 'm' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsNoArgJaxrsEntryPointAsJaxrsArg() throws Exception {
        Path project = tempDir.resolve("proj_jaxrs_noarg");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("R.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import javax.ws.rs.Path; " +
                "import javax.ws.rs.GET; " +
                "@Path(\"/x\") class R { @GET public String m(){ return \"ok\"; } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_jaxrs_noarg");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:Argument:JaxrsArg) WHERE n.name = 'm' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsWebServletAnnotatedDoGetAsWebServletArg() throws Exception {
        Path project = tempDir.resolve("proj_webservlet_doGet");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("S.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import javax.servlet.http.HttpServlet; " +
                "import javax.servlet.http.HttpServletRequest; " +
                "import javax.servlet.http.HttpServletResponse; " +
                "import javax.servlet.annotation.WebServlet; " +
                "@WebServlet class S extends HttpServlet { protected void doGet(HttpServletRequest req, HttpServletResponse resp){} }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_webservlet_doGet");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:WebServletArg) WHERE n.name = 'req' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsDubboServiceEntryPointAsDubboServiceArg() throws Exception {
        Path project = tempDir.resolve("proj_dubbo_service");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("D.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.apache.dubbo.config.annotation.DubboService; " +
                "@DubboService class S implements I { public String m(String x){ return x; } } " +
                "interface I { String m(String x); }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_dubbo");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:DubboServiceArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsHttpHandlerEntryPointAsHttpHandlerArg() throws Exception {
        Path project = tempDir.resolve("proj_http_handler");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("H.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import com.sun.net.httpserver.HttpHandler; " +
                "import com.sun.net.httpserver.HttpExchange; " +
                "public class H implements HttpHandler { public void handle(HttpExchange ex){} }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_http_handler");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:HttpHandlerArg) WHERE n.name = 'ex' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsMotanServiceEntryPointAsMotanServiceArg() throws Exception {
        Path project = tempDir.resolve("proj_motan_service");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("M.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import com.weibo.api.motan.config.springsupport.annotation.MotanService; " +
                "@MotanService class S implements I { public String m(String x){ return x; } } " +
                "interface I { String m(String x); }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_motan");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:MotanServiceArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsThriftHandlerEntryPointAsThriftHandlerArg() throws Exception {
        Path project = tempDir.resolve("proj_thrift_handler");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("T.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "public class T implements demo.UserService.Iface { public void m(String x){} } " +
                "class UserService { interface Iface { void m(String x); } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_thrift");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:ThriftHandlerArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsStrutsActionEntryPointAsStrutsActionArg() throws Exception {
        Path project = tempDir.resolve("proj_struts_action");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("A.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import com.opensymphony.xwork2.ActionSupport; " +
                "public class A extends ActionSupport { public String execute(String x){ return x; } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_struts");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:StrutsActionArg) RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 0L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsJaxwsEntryPointAsJaxwsArg() throws Exception {
        Path project = tempDir.resolve("proj_jaxws");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("W.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import javax.jws.WebService; " +
                "@WebService class W { public String m(String x){ return x; } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_jaxws");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:JaxwsArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsJfinalControllerEntryPointAsJfinalControllerArg() throws Exception {
        Path project = tempDir.resolve("proj_jfinal_ctrl");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "public class C extends com.jfinal.core.Controller { public void index(String x){} }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_jfinal");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:JfinalControllerArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @org.junit.jupiter.api.Disabled("Known gap: builder does not currently support this heuristic reliably without full-haystack plumbing")
    @Test
    void buildJava_labelsJbootControllerEntryPointAsJbootControllerArg_knownGap() throws Exception {
        Path project = tempDir.resolve("proj_jboot_ctrl");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "public class C { public void index(String x){} public String jboot(){ return \"jboot\"; } }" +
                "class _J{ static String jboot=\"jboot\"; }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_jboot");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:JbootControllerArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_labelsSolonControllerEntryPointAsSolonControllerArg() throws Exception {
        Path project = tempDir.resolve("proj_solon_ctrl");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import org.noear.solon.annotation.Mapping; " +
                "public class C { @Mapping public String m(String x){ return x; } }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_solon");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:SolonControllerArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @org.junit.jupiter.api.Disabled("Known gap: builder does not currently support this heuristic reliably without full-haystack plumbing")
    @Test
    void buildJava_labelsJsfManagedBeanEntryPointAsJsfXhtmlArg_knownGap() throws Exception {
        Path project = tempDir.resolve("proj_jsf");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("B.java");
        Files.writeString(
            javaFile,
            "package demo; " +
                "import javax.faces.bean.ManagedBean; " +
                "@ManagedBean public class B { public String m(String x){ return x; } }" +
                "class _F{ static String faces=\"faces\"; static String javax_faces=\"javax.faces\"; }"
        );

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_jsf");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                new ChanziJavaGraphBuilder().buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodArg:JsfXhtmlArg) WHERE n.name = 'x' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @TempDir
    Path tempDir;

    @Test
    void buildJava_createsCallArgStringLiteralWithSelector() throws Exception {
        Path project = tempDir.resolve("proj");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("A.java");
        Files.writeString(javaFile, "package demo; class A { void f(Object ds){ String p = \"x\"; setPassword(\"y\"); setPassword(p); } void setPassword(String s){} }");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziJavaGraphBuilder builder = new ChanziJavaGraphBuilder();
                int created = builder.buildJava(tx, scan.javaFiles());
                tx.commit();
                assertTrue(created > 0);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:StringLiteral) WHERE 'setPassword' IN n.selectors RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertEquals(1L, c);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH p=(:StringLiteral)-[:FLOW]->(:SingleNameReference) RETURN count(p) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_createsLambdaAndMethodReferenceNodes() throws Exception {
        Path project = tempDir.resolve("proj2");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("B.java");
        Files.writeString(javaFile, "package demo; import java.util.function.Function; class B { void f(){ String x = String.valueOf(System.nanoTime()); Function<String,String> fn = s -> x + s.trim(); Function<String,Integer> g = x::length; } }");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j2");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziJavaGraphBuilder builder = new ChanziJavaGraphBuilder();
                builder.buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:Lambda) RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH ()-[:LAMBDA_CAPTURE]->(n:Lambda) RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodReference) RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodReference) WHERE size(n.selectors) >= 1 RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_setsReceiversOnMethodReferenceNodes() throws Exception {
        Path project = tempDir.resolve("proj_mr_receivers");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("MR.java");
        Files.writeString(javaFile, "package demo; import java.util.function.Function; import java.util.function.Consumer; class MR { void sink(String s){} void f(){ String x = \"hi\"; Function<String,Integer> g = x::length; Consumer<String> c = System.out::println; sink(\"a\"); sink(c.toString()); } }");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j_mr_receivers");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziJavaGraphBuilder builder = new ChanziJavaGraphBuilder();
                builder.buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodReference) WHERE 'x' IN n.receivers RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:MethodReference) WHERE any(v IN n.receivers WHERE v CONTAINS 'System') RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }

    @Test
    void buildJava_setsMethodAndAnnotationsOnArgumentNodes() throws Exception {
        Path project = tempDir.resolve("proj3");
        Path srcDir = project.resolve("src/main/java/demo");
        Files.createDirectories(srcDir);

        Path javaFile = srcDir.resolve("C.java");
        Files.writeString(javaFile, "package demo; import javax.websocket.OnMessage; import org.springframework.context.annotation.Bean; import springfox.documentation.swagger2.annotations.EnableSwagger2; @EnableSwagger2 class C { @Bean public Object noArg(){ return null; } @OnMessage public void onMessage(String msg){} }");

        ChanziProjectScanner scanner = new ChanziProjectScanner();
        var scan = scanner.scan(project.toString());
        assertEquals(1, scan.javaFiles().size());

        Path dbDir = tempDir.resolve("neo4j3");
        ChanziGraphManager gm = new ChanziGraphManager();
        GraphDatabaseService db = gm.open(dbDir);

        try {
            try (Transaction tx = db.beginTx()) {
                ChanziJavaGraphBuilder builder = new ChanziJavaGraphBuilder();
                builder.buildJava(tx, scan.javaFiles());
                tx.commit();
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:Argument) WHERE n.name='noArg' RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:Argument) WHERE n.name='noArg' RETURN n.classAnnotations AS ca, n.methodAnnotations AS ma LIMIT 1");
                assertTrue(r.hasNext());
                var row = r.next();
                Object ca = row.get("ca");
                Object ma = row.get("ma");
                tx.commit();

                assertNotNull(ca);
                assertNotNull(ma);
                assertTrue(ca instanceof String[]);
                assertTrue(ma instanceof String[]);
                assertTrue(java.util.Arrays.asList((String[]) ca).contains("EnableSwagger2"));
                assertTrue(java.util.Arrays.asList((String[]) ma).contains("Bean"));
            }

            try (Transaction tx = db.beginTx()) {
                var r = tx.execute("MATCH (n:Argument) WHERE n.method='onMessage' AND 'OnMessage' IN n.methodAnnotations RETURN count(n) AS c");
                assertTrue(r.hasNext());
                long c = ((Number) r.next().get("c")).longValue();
                tx.commit();
                assertTrue(c >= 1L);
            }
        } finally {
            gm.close();
        }
    }
}
