package m40code.engine.chanzi;

import m40code.engine.chanzi.graph.GraphSchema;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChanziSchemaGapAnalyzer {

    private static final Pattern DOT_PROP_PATTERN = Pattern.compile("\\b([A-Za-z_][A-Za-z0-9_]*)\\.([A-Za-z_][A-Za-z0-9_]*)");

    public GapReport analyze(List<ChanziRuleRunner.RuleItem> rules, ChanziRuleContractExtractor.Contract contract, ProvidedSchema provided) {
        if (contract == null) {
            return new GapReport(List.of(), List.of(), List.of());
        }

        Set<String> providedLabels = provided == null ? Set.of() : provided.labels();
        Set<String> providedRels = provided == null ? Set.of() : provided.relTypes();
        Set<String> providedProps = provided == null ? Set.of() : provided.props();

        java.util.List<Gap> p0 = new java.util.ArrayList<>();
        java.util.List<Gap> p1 = new java.util.ArrayList<>();

        for (String l : contract.labels()) {
            if (l != null && !l.isBlank() && !providedLabels.contains(l)) {
                p0.add(new Gap("Label:" + l));
            }
        }
        for (String r : contract.relationshipTypes()) {
            if (r != null && !r.isBlank() && !providedRels.contains(r)) {
                p0.add(new Gap("Rel:" + r));
            }
        }

        java.util.Set<String> whereProps = new java.util.LinkedHashSet<>();
        java.util.Set<String> returnProps = new java.util.LinkedHashSet<>();

        if (rules != null) {
            for (ChanziRuleRunner.RuleItem rule : rules) {
                if (rule == null || rule.cypher() == null) {
                    continue;
                }
                String cypher = rule.cypher();
                String lower = cypher.toLowerCase(java.util.Locale.ROOT);

                int whereIdx = lower.indexOf("where");
                if (whereIdx >= 0) {
                    int returnIdx = lower.indexOf("return", whereIdx);
                    String where = returnIdx >= 0 ? cypher.substring(whereIdx, returnIdx) : cypher.substring(whereIdx);
                    Matcher pm = DOT_PROP_PATTERN.matcher(where);
                    while (pm.find()) {
                        whereProps.add(pm.group(2));
                    }
                }

                int returnIdx = lower.indexOf("return");
                if (returnIdx >= 0) {
                    String ret = cypher.substring(returnIdx);
                    Matcher pm = DOT_PROP_PATTERN.matcher(ret);
                    while (pm.find()) {
                        returnProps.add(pm.group(2));
                    }
                }
            }
        }

        for (String p : contract.properties()) {
            if (p == null || p.isBlank()) {
                continue;
            }
            if (providedProps.contains(p)) {
                continue;
            }

            if (whereProps.contains(p)) {
                p0.add(new Gap("Prop:" + p));
                continue;
            }
            if (returnProps.contains(p)) {
                p1.add(new Gap("Prop:" + p));
                continue;
            }

            p1.add(new Gap("Prop:" + p));
        }

        return new GapReport(p0, p1, List.of());
    }

    public record Gap(String key) {
    }

    public record GapReport(List<Gap> p0, List<Gap> p1, List<Gap> p2) {
    }

    public record ProvidedSchema(Set<String> labels, Set<String> relTypes, Set<String> props) {
        public static ProvidedSchema fromGraphSchema() {
            Set<String> labels = new LinkedHashSet<>();
            labels.add(GraphSchema.Labels.CALL_ARG);
            labels.add(GraphSchema.Labels.METHOD_ARG);
            labels.add(GraphSchema.Labels.PROPERTIES_KV);
            labels.add(GraphSchema.Labels.YAML_KV);
            labels.add(GraphSchema.Labels.POM_PROPERTY);
            labels.add(GraphSchema.Labels.POM_DEPENDENCY);
            labels.add(GraphSchema.Labels.GRADLE_DEPENDENCY);
            labels.add(GraphSchema.Labels.XML_ELEMENT);
            labels.add(GraphSchema.Labels.LAMBDA);
            labels.add(GraphSchema.Labels.METHOD_REFERENCE);
            labels.add(GraphSchema.Labels.METHOD_BINDING);
            labels.add(GraphSchema.Labels.DUBBO_SERVICE_ARG);
            labels.add(GraphSchema.Labels.JSF_XHTML_ARG);
            labels.add(GraphSchema.Labels.JAXWS_ARG);
            labels.add(GraphSchema.Labels.STRUTS_ACTION_ARG);
            labels.add(GraphSchema.Labels.THRIFT_HANDLER_ARG);
            labels.add(GraphSchema.Labels.NETTY_HANDLER_ARG);
            labels.add(GraphSchema.Labels.JFINAL_CONTROLLER_ARG);
            labels.add(GraphSchema.Labels.JBOOT_CONTROLLER_ARG);
            labels.add(GraphSchema.Labels.SPRING_CONTROLLER_ARG);
            labels.add(GraphSchema.Labels.SOLON_CONTROLLER_ARG);
            labels.add(GraphSchema.Labels.SPRING_INTERCEPTOR_ARG);
            labels.add(GraphSchema.Labels.JSP_SERVICE_ARG);
            labels.add(GraphSchema.Labels.WEB_SERVLET_ARG);
            labels.add(GraphSchema.Labels.WEB_XML_SERVLET_ARG);
            labels.add(GraphSchema.Labels.WEB_XML_FILTER_ARG);
            labels.add(GraphSchema.Labels.JAXRS_ARG);
            labels.add(GraphSchema.Labels.HTTP_HANDLER_ARG);
            labels.add(GraphSchema.Labels.MYBATIS_XML_UNSAFE_ARG);
            labels.add(GraphSchema.Labels.MYBATIS_ANNOTATION_UNSAFE_ARG);
            labels.add(GraphSchema.Labels.MYBATIS_METHOD_ARG);
            labels.add(GraphSchema.Labels.STRING_LITERAL);
            labels.add(GraphSchema.Labels.ASSIGN_LEFT);
            labels.add(GraphSchema.Labels.LOCAL_DECLARATION);
            labels.add(GraphSchema.Labels.TRUE_LITERAL);
            labels.add(GraphSchema.Labels.ARGUMENT);
            labels.add(GraphSchema.Labels.THIS_REFERENCE);
            labels.add(GraphSchema.Labels.RECEIVER);
            labels.add(GraphSchema.Labels.RETURN_ARG);

            Set<String> rels = new LinkedHashSet<>();
            rels.add(GraphSchema.Rels.FLOW);
            rels.add(GraphSchema.Rels.LAMBDA_PARAM);
            rels.add(GraphSchema.Rels.LAMBDA_CAPTURE);

            Set<String> props = new LinkedHashSet<>();
            props.add(GraphSchema.Props.NAME);
            props.add(GraphSchema.Props.VALUE);
            props.add(GraphSchema.Props.TYPE);
            props.add(GraphSchema.Props.FILE_PATH);
            props.add(GraphSchema.Props.FILE_NAME);
            props.add(GraphSchema.Props.START_LINE_NUMBER);
            props.add(GraphSchema.Props.SELECTORS);
            props.add(GraphSchema.Props.RECEIVERS);
            props.add(GraphSchema.Props.RECEIVER_TYPES);
            props.add(GraphSchema.Props.RETURN_TYPES);
            props.add(GraphSchema.Props.ARG_POSITION);
            props.add(GraphSchema.Props.FLAT_ARGS);
            props.add(GraphSchema.Props.INNER_TEXT);
            props.add(GraphSchema.Props.QNAME);
            props.add(GraphSchema.Props.SOURCE_START);
            props.add(GraphSchema.Props.SOURCE_END);
            props.add(GraphSchema.Props.ALLOCATION_CLASS_NAME);
            props.add(GraphSchema.Props.METHOD);
            props.add(GraphSchema.Props.CLASS_ANNOTATIONS);
            props.add(GraphSchema.Props.METHOD_ANNOTATIONS);
            props.add(GraphSchema.Props.PARAM_ANNOTATIONS);
            props.add(GraphSchema.Props.ASSIGN_RIGHT);
            props.add(GraphSchema.Props.SELECTOR);
            props.add(GraphSchema.Props.GROUP_ID);
            props.add(GraphSchema.Props.ARTIFACT_ID);
            props.add(GraphSchema.Props.VERSION);
            props.add(GraphSchema.Props.REAL_VERSION);
            props.add(GraphSchema.Props.REAL_VERSION_NORMALIZED);

            return new ProvidedSchema(labels, rels, props);
        }
    }
}
