package m40code.engine.chanzi.sources;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrameworkSourceCatalogTest {

    @Test
    void labelsForEntryPoint_springController() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "",
            List.of(),
            List.of("RestController"),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("m", List.of(), List.of());
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("SpringControllerArg"));
    }

    @Test
    void labelsForEntryPoint_servletDoGet() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "HttpServlet",
            List.of(),
            List.of(),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("doGet", List.of(), List.of("HttpServletRequest", "HttpServletResponse"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertFalse(labels.contains("WebServletArg"));
    }

    @Test
    void labelsForEntryPoint_webServletAnnotatedDoGet() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "HttpServlet",
            List.of(),
            List.of("javax.servlet.annotation.WebServlet"),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("doGet", List.of(), List.of("HttpServletRequest", "HttpServletResponse"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("WebServletArg"));
    }

    @Test
    void labelsForEntryPoint_webXmlServlet() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "HttpServlet",
            List.of(),
            List.of(),
            true,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("service", List.of(), List.of("HttpServletRequest", "HttpServletResponse"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("WebXmlServletArg"));
    }

    @Test
    void labelsForEntryPoint_webXmlFilter() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "java.lang.Object",
            List.of("javax.servlet.Filter"),
            List.of(),
            false,
            true
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("doFilter", List.of(), List.of("ServletRequest"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("WebXmlFilterArg"));
    }

    @Test
    void labelsForEntryPoint_jaxrs_requiresPathAndHttpMethodAnnotation() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "java.lang.Object",
            List.of(),
            List.of("javax.ws.rs.Path"),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("m", List.of("GET"), List.of("String"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("JaxrsArg"));
    }

    @Test
    void labelsForEntryPoint_springInterceptor_requiresHttpServletRequestFirstParam() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "java.lang.Object",
            List.of("org.springframework.web.servlet.HandlerInterceptor"),
            List.of(),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("preHandle", List.of(), List.of("HttpServletRequest"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("SpringInterceptorArg"));
    }

    @Test
    void labelsForEntryPoint_nettyHandler_requiresChannelHandlerContextFirstParam() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "X",
            "java.lang.Object",
            List.of("io.netty.channel.ChannelInboundHandler"),
            List.of(),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("channelRead", List.of(), List.of("ChannelHandlerContext"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("NettyHandlerArg"));
    }

    @Test
    void labelsForEntryPoint_dubboService_byQualifiedAnnotation() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "UserServiceImpl",
            "java.lang.Object",
            List.of("com.foo.UserService"),
            List.of("org.apache.dubbo.config.annotation.DubboService"),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("getUser", List.of(), List.of("String"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("DubboServiceArg"));
    }

    @Test
    void labelsForEntryPoint_springService_isNotDubbo() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "UserServiceImpl",
            "java.lang.Object",
            List.of("com.foo.UserService"),
            List.of("org.springframework.stereotype.Service"),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("getUser", List.of(), List.of("String"));
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertFalse(labels.contains("DubboServiceArg"));
    }

    @Test
    void labelsForEntryPoint_jfinalController_byQualifiedSuperclass() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "UserController",
            "com.jfinal.core.Controller",
            List.of(),
            List.of(),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("index", List.of(), List.of());
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("JfinalControllerArg"));
    }

    @Test
    void labelsForEntryPoint_motanService_byQualifiedAnnotation() {
        FrameworkSourceCatalog.TypeInfo type = FrameworkSourceCatalog.TypeInfo.from(
            "RemoteServiceImpl",
            "java.lang.Object",
            List.of("com.foo.RemoteService"),
            List.of("com.weibo.api.motan.config.springsupport.annotation.MotanService"),
            false,
            false
        );
        FrameworkSourceCatalog.MethodInfo method = new FrameworkSourceCatalog.MethodInfo("call", List.of(), List.of());
        List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(type, method);
        assertTrue(labels.contains("MotanServiceArg"));
    }
}
