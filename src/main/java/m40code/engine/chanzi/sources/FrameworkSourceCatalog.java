package m40code.engine.chanzi.sources;

import org.eclipse.jdt.internal.compiler.ast.Annotation;
import org.eclipse.jdt.internal.compiler.ast.TypeReference;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public final class FrameworkSourceCatalog {

    private FrameworkSourceCatalog() {
    }

    public static List<String> labelsForEntryPoint(TypeInfo type, MethodInfo method) {
        if (type == null) {
            type = TypeInfo.empty();
        }
        if (method == null) {
            method = MethodInfo.empty();
        }

        LinkedHashSet<String> out = new LinkedHashSet<>();

        String methodName = lower(method.name);
        if ("_jspservice".equals(methodName)) {
            out.add("JspServiceArg");
        }

        if (type.isSpringController || method.hasAnyAnnotation("RequestMapping", "GetMapping", "PostMapping", "PutMapping", "DeleteMapping", "PatchMapping")) {
            out.add("SpringControllerArg");
        }

        if (type.isSpringInterceptor
            && isAny(methodName, "prehandle", "posthandle", "aftercompletion")
            && "HttpServletRequest".equals(method.firstParamType())) {
            out.add("SpringInterceptorArg");
        }

        boolean hasWebServlet = hasAny(type.annotations, "WebServlet");
        boolean hasWebFilter = hasAny(type.annotations, "WebFilter");
        if (type.isServlet && hasWebServlet && isAny(methodName, "doget", "dopost", "dohead", "doput", "dodelete", "dooptions", "service")) {
            out.add("WebServletArg");
        }

        if (type.isWebXmlServlet && isAny(methodName, "doget", "dopost", "dohead", "doput", "dodelete", "dooptions", "service")) {
            out.add("WebXmlServletArg");
        }

        if (type.isFilter && hasWebFilter && isAny(methodName, "dofilter")) {
            out.add("WebFilterArg");
        }

        if (type.isWebXmlFilter && isAny(methodName, "dofilter")) {
            out.add("WebXmlFilterArg");
        }

        if (type.isJaxrsResource && method.hasAnyAnnotation("GET", "POST", "PUT", "DELETE", "PATCH")) {
            out.add("JaxrsArg");
        }

        if (type.isJaxwsService || method.hasAnyAnnotation("WebMethod")) {
            out.add("JaxwsArg");
        }

        if (type.isDubboService) {
            out.add("DubboServiceArg");
        }

        if (type.isThriftHandler) {
            out.add("ThriftHandlerArg");
        }

        if (type.isNettyHandler
            && isAny(methodName, "channelread", "channelread0")
            && "ChannelHandlerContext".equals(method.firstParamType())) {
            out.add("NettyHandlerArg");
        }

        if (type.isStrutsAction) {
            out.add("StrutsActionArg");
        }

        if (type.isJfinalController) {
            out.add("JfinalControllerArg");
        }

        if (type.isJbootController) {
            out.add("JbootControllerArg");
        }

        if (type.isSolonController || method.hasAnyAnnotation("Mapping")) {
            out.add("SolonControllerArg");
        }

        if (type.isJsfManagedBean) {
            out.add("JsfXhtmlArg");
        }

        if (type.isHttpHandler && isAny(methodName, "handle")) {
            out.add("HttpHandlerArg");
        }

        if (type.isMotanService) {
            out.add("MotanServiceArg");
        }

        return List.copyOf(out);
    }

    public static TypeInfo typeInfo(String name, TypeReference superclass, TypeReference[] interfaces, Annotation[] annotations, boolean isWebXmlServlet, boolean isWebXmlFilter) {
        List<String> ann = annotationNames(annotations);
        String superName = typeNameText(superclass);
        List<String> ifaces = new ArrayList<>();
        if (interfaces != null) {
            for (TypeReference tr : interfaces) {
                ifaces.add(typeNameText(tr));
            }
        }

        return TypeInfo.from(name, superName, ifaces, ann, isWebXmlServlet, isWebXmlFilter);
    }

    public static TypeInfo typeInfoFromStrings(String name, String superclass, List<String> interfaces, List<String> annotations, boolean isWebXmlServlet, boolean isWebXmlFilter) {
        return TypeInfo.from(name, superclass, interfaces, annotations, isWebXmlServlet, isWebXmlFilter);
    }

    public static MethodInfo methodInfo(String name, Annotation[] annotations, List<String> paramTypes) {
        return new MethodInfo(name, annotationNames(annotations), paramTypes == null ? List.of() : List.copyOf(paramTypes));
    }

    public record TypeInfo(
        String name,
        String superclass,
        List<String> interfaces,
        List<String> annotations,
        boolean isSpringController,
        boolean isSpringInterceptor,
        boolean isServlet,
        boolean isFilter,
        boolean isJaxwsService,
        boolean isJaxrsResource,
        boolean isDubboService,
        boolean isThriftHandler,
        boolean isNettyHandler,
        boolean isStrutsAction,
        boolean isJfinalController,
        boolean isJbootController,
        boolean isSolonController,
        boolean isJsfManagedBean,
        boolean isHttpHandler,
        boolean isMotanService,
        boolean isWebXmlServlet,
        boolean isWebXmlFilter
    ) {

        public static TypeInfo empty() {
            return new TypeInfo("", "", List.of(), List.of(), false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false);
        }

        static TypeInfo from(String name, String superclass, List<String> interfaces, List<String> annotations, boolean webXmlServlet, boolean webXmlFilter) {
            String n = name == null ? "" : name;
            String s = superclass == null ? "" : superclass;
            List<String> ifaces = interfaces == null ? List.of() : interfaces;
            List<String> ann = annotations == null ? List.of() : annotations;

            String haystack = lower(n + " " + s + " " + String.join(" ", ifaces) + " " + String.join(" ", ann));

            boolean springController = hasAny(ann, "Controller", "RestController") || hasAny(ann, "RequestMapping");
            boolean springInterceptor = containsAny(s, "HandlerInterceptor") || containsAnyJoin(ifaces, "HandlerInterceptor");

        boolean servlet = containsAny(s, "HttpServlet") || containsAnyJoin(ifaces, "Servlet");
        boolean filter = containsAnyJoin(ifaces, "Filter");

        boolean hasWebFilter = hasAny(ann, "WebFilter");

            boolean jaxws = hasAny(ann, "WebService") || hasAny(ann, "WebServiceProvider");
            boolean jaxrs = hasAny(ann, "Path");
            boolean dubbo = hasAny(ann, "DubboService", "Service") && containsAny(haystack, "dubbo", "com.alibaba.dubbo", "org.apache.dubbo");
            boolean thrift = hasAnyThriftIface(ifaces) || containsAny(haystack, "thrift", "processor");
            boolean netty = containsAnyJoin(ifaces, "ChannelInboundHandler", "ChannelHandler");
            boolean struts = containsAny(s, "ActionSupport") || containsAnyJoin(ifaces, "Action");
            boolean jfinal = containsAny(s, "Controller") && containsAny(haystack, "jfinal");
            boolean jboot = containsAny(haystack, "jboot");
            boolean solon = hasAny(ann, "Mapping", "Controller") && containsAny(haystack, "solon", "noear");
            boolean jsf = hasAny(ann, "ManagedBean", "Named") && containsAny(haystack, "faces", "javax.faces");
            boolean httpHandler = containsAnyJoin(ifaces, "HttpHandler");
            boolean motan = containsAny(haystack, "motan", "com.weibo.api.motan");

            return new TypeInfo(
                n,
                s,
                ifaces,
                ann,
                springController,
                springInterceptor,
                servlet,
                filter,
                jaxws,
                jaxrs,
                dubbo,
                thrift,
                netty,
                struts,
                jfinal,
                jboot,
                solon,
                jsf,
                httpHandler,
                motan,
                webXmlServlet,
                webXmlFilter
            );
        }

        private static boolean hasAnyThriftIface(List<String> interfaces) {
            if (interfaces == null || interfaces.isEmpty()) {
                return false;
            }
            for (String s : interfaces) {
                if (s == null || s.isBlank()) {
                    continue;
                }
                String v = s;
                int gen = v.indexOf('<');
                if (gen >= 0) {
                    v = v.substring(0, gen);
                }
                String low = v.toLowerCase(Locale.ROOT);
                if (low.endsWith(".iface") || low.endsWith("$iface")) {
                    return true;
                }
            }
            return false;
        }
    }

    public record MethodInfo(String name, List<String> annotations, List<String> paramTypes) {
        public static MethodInfo empty() {
            return new MethodInfo("", List.of(), List.of());
        }

        boolean hasAnyAnnotation(String... names) {
            return hasAny(annotations, names);
        }

        String firstParamType() {
            if (paramTypes == null || paramTypes.isEmpty()) {
                return "";
            }
            String t = paramTypes.get(0);
            return t == null ? "" : t;
        }
    }

    private static List<String> annotationNames(Annotation[] annotations) {
        if (annotations == null || annotations.length == 0) {
            return List.of();
        }
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (Annotation a : annotations) {
            if (a == null) {
                continue;
            }
            String s;
            if (a.type != null) {
                s = typeNameText(a.type);
            } else {
                s = parseAnnotationFromToString(String.valueOf(a));
            }
            if (!s.isBlank()) {
                out.add(s);
            }
        }
        return List.copyOf(out);
    }

    private static String parseAnnotationFromToString(String s) {
        if (s == null || s.isBlank()) {
            return "";
        }
        String v = s.trim();
        if (v.startsWith("@")) {
            v = v.substring(1);
        }
        int paren = v.indexOf('(');
        if (paren >= 0) {
            v = v.substring(0, paren);
        }
        v = v.trim();
        if (v.isBlank()) {
            return "";
        }
        int space = v.indexOf(' ');
        if (space >= 0) {
            v = v.substring(0, space);
        }
        return v;
    }

    private static String typeNameText(TypeReference tr) {
        if (tr == null) {
            return "";
        }
        try {
            char[][] tokens = tr.getTypeName();
            if (tokens == null || tokens.length == 0) {
                char[] last = tr.getLastToken();
                String out = last == null ? "" : new String(last);
                return out.isBlank() ? String.valueOf(tr) : out;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < tokens.length; i++) {
                if (tokens[i] == null || tokens[i].length == 0) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append('.');
                }
                sb.append(tokens[i]);
            }
            String out = sb.toString();
            if (!out.isBlank()) {
                return out;
            }

            char[] last = tr.getLastToken();
            String alt = last == null ? "" : new String(last);
            return alt.isBlank() ? String.valueOf(tr) : alt;
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean hasAny(List<String> haystack, String... needles) {
        if (haystack == null || haystack.isEmpty() || needles == null) {
            return false;
        }
        for (String n : needles) {
            if (n == null || n.isBlank()) {
                continue;
            }
            for (String h : haystack) {
                if (h != null && !h.isBlank() && h.contains(n)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsAny(String s, String... needles) {
        if (s == null || s.isBlank() || needles == null) {
            return false;
        }
        for (String n : needles) {
            if (n != null && !n.isBlank() && s.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAnyJoin(List<String> parts, String... needles) {
        if (parts == null) {
            return false;
        }
        for (String p : parts) {
            if (containsAny(p, needles)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAnyJoin(List<String> parts, String needle) {
        return containsAnyJoin(parts, new String[]{needle});
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }

    private static boolean isAny(String s, String... names) {
        for (String n : names) {
            if (n != null && n.equals(s)) {
                return true;
            }
        }
        return false;
    }
}
