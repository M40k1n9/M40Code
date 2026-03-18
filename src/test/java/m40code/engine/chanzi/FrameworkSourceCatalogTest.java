package m40code.engine.chanzi;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrameworkSourceCatalogTest {

    @Test
    void labelsForEntryPoint_addsWebFilterArgForWebFilterAnnotation() {
        var type = new m40code.engine.chanzi.sources.FrameworkSourceCatalog.TypeInfo(
            "DemoFilter",
            "",
            List.of("Filter"),
            List.of("WebFilter"),
            false,
            false,
            false,
            true,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false
        );

        var method = new m40code.engine.chanzi.sources.FrameworkSourceCatalog.MethodInfo("doFilter", List.of(), List.of("ServletRequest"));
        var labels = m40code.engine.chanzi.sources.FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("WebFilterArg"));
    }
}
