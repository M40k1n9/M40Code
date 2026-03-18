package m40code.engine.chanzi.builders;

import lombok.extern.slf4j.Slf4j;
import m40code.engine.chanzi.ChanziProjectScanner;
import m40code.engine.chanzi.jsp.ChanziJspBatchCompiler;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class ChanziJspGraphBuilder {

    public List<ChanziProjectScanner.SourceFile> compileJspToJavaSources(Path projectRoot, Path outputDir) {
        if (projectRoot == null || outputDir == null) {
            return List.of();
        }
        if (!Files.isDirectory(projectRoot)) {
            return List.of();
        }

        try {
            Files.createDirectories(outputDir);
        } catch (Exception ignore) {
            return List.of();
        }

        try {
            new ChanziJspBatchCompiler().compileWebapp(projectRoot, outputDir);
        } catch (Exception e) {
            log.warn("JSP compilation failed: {}", e.getMessage());
            return List.of();
        }

        List<ChanziProjectScanner.SourceFile> out = new ArrayList<>();
        try (var stream = Files.walk(outputDir)) {
            stream
                .filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".java"))
                .forEach(p -> out.add(ChanziProjectScanner.SourceFile.fromPath(p, 2L * 1024 * 1024)));
        } catch (Exception ignore) {
            return List.of();
        }

        return out;
    }
}
