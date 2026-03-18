package m40code.engine.chanzi.graph;

public final class GraphSchema {

    private GraphSchema() {
    }

    public static final class Labels {
        public static final String CALL_ARG = "CallArg";
        public static final String PROPERTIES_KV = "PropertiesKeyValue";
        public static final String YAML_KV = "YmlKeyValue";
        public static final String POM_PROPERTY = "PomProperty";
        public static final String POM_DEPENDENCY = "PomDependency";
        public static final String GRADLE_DEPENDENCY = "GradleDependency";
        public static final String XML_ELEMENT = "XmlElement";
        public static final String METHOD_ARG = "MethodArg";
        public static final String LAMBDA = "Lambda";
        public static final String METHOD_REFERENCE = "MethodReference";
        public static final String METHOD_BINDING = "MethodBinding";
        public static final String ALLOCATION_ARG = "AllocationArg";
        public static final String RETURN_ARG = "ReturnArg";
        public static final String ARGUMENT = "Argument";

        public static final String DUBBO_SERVICE_ARG = "DubboServiceArg";
        public static final String JSF_XHTML_ARG = "JsfXhtmlArg";
        public static final String JAXWS_ARG = "JaxwsArg";
        public static final String STRUTS_ACTION_ARG = "StrutsActionArg";
        public static final String THRIFT_HANDLER_ARG = "ThriftHandlerArg";
        public static final String NETTY_HANDLER_ARG = "NettyHandlerArg";
        public static final String JFINAL_CONTROLLER_ARG = "JfinalControllerArg";
        public static final String JBOOT_CONTROLLER_ARG = "JbootControllerArg";
        public static final String SPRING_CONTROLLER_ARG = "SpringControllerArg";
        public static final String SOLON_CONTROLLER_ARG = "SolonControllerArg";
        public static final String SPRING_INTERCEPTOR_ARG = "SpringInterceptorArg";
        public static final String JSP_SERVICE_ARG = "JspServiceArg";
        public static final String WEB_SERVLET_ARG = "WebServletArg";
        public static final String WEB_XML_SERVLET_ARG = "WebXmlServletArg";
        public static final String WEB_XML_FILTER_ARG = "WebXmlFilterArg";
        public static final String JAXRS_ARG = "JaxrsArg";
        public static final String HTTP_HANDLER_ARG = "HttpHandlerArg";

        public static final String MYBATIS_XML_UNSAFE_ARG = "MybatisXmlUnsafeArg";
        public static final String MYBATIS_ANNOTATION_UNSAFE_ARG = "MybatisAnnotationUnsafeArg";
        public static final String MYBATIS_METHOD_ARG = "MybatisMethodArg";

        public static final String STRING_LITERAL = "StringLiteral";
        public static final String ASSIGN_LEFT = "AssignLeft";
        public static final String LOCAL_DECLARATION = "LocalDeclaration";
        public static final String TRUE_LITERAL = "TrueLiteral";
        public static final String THIS_REFERENCE = "ThisReference";
        public static final String RECEIVER = "Receiver";


        private Labels() {
        }
    }

    public static final class Props {
        public static final String NAME = "name";
        public static final String VALUE = "value";
        public static final String TYPE = "type";

        public static final String FILE_PATH = "filePath";
        public static final String FILE_NAME = "fileName";
        public static final String START_LINE_NUMBER = "startLineNumber";
        public static final String HASHCODE = "hashcode";
        public static final String CODE = "code";
        public static final String START_COLUMN_NUMBER = "startColumnNumber";
        public static final String END_LINE_NUMBER = "endLineNumber";
        public static final String END_COLUMN_NUMBER = "endColumnNumber";

        public static final String SELECTORS = "selectors";
        public static final String RECEIVERS = "receivers";
        public static final String RECEIVER_TYPES = "receiverTypes";
        public static final String RETURN_TYPES = "returnTypes";
        public static final String ARG_POSITION = "argPosition";

        public static final String SOURCE_START = "sourceStart";
        public static final String SOURCE_END = "sourceEnd";

        public static final String ALLOCATION_CLASS_NAME = "AllocationClassName";
        public static final String ALLOCATION_FULL_CLASS_NAME = "AllocationFullClassName";
        public static final String METHOD = "method";

        public static final String CLASS_ANNOTATIONS = "classAnnotations";
        public static final String METHOD_ANNOTATIONS = "methodAnnotations";
        public static final String PARAM_ANNOTATIONS = "paramAnnotations";
        public static final String ASSIGN_RIGHT = "assignRight";
        public static final String FLAT_ARGS = "flatArgs";

        public static final String INNER_TEXT = "innerText";
        public static final String QNAME = "qName";

        public static final String SELECTOR = "selector";

        public static final String SELECTOR_SOURCE_START = "selectorSourceStart";
        public static final String SELECTOR_SOURCE_END = "selectorSourceEnd";

        public static final String GROUP_ID = "groupId";
        public static final String ARTIFACT_ID = "artifactId";
        public static final String VERSION = "version";
        public static final String REAL_VERSION = "realVersion";
        public static final String REAL_VERSION_NORMALIZED = "realVersionNormalized";

        private Props() {
        }
    }

    public static final class Rels {
        public static final String FLOW = "FLOW";
        public static final String LAMBDA_PARAM = "LAMBDA_PARAM";
        public static final String LAMBDA_CAPTURE = "LAMBDA_CAPTURE";

        private Rels() {
        }
    }
}
