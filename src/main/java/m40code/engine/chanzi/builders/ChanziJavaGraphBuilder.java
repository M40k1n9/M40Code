package m40code.engine.chanzi.builders;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.jdt.core.compiler.CharOperation;
import org.eclipse.jdt.internal.compiler.ASTVisitor;
import org.eclipse.jdt.internal.compiler.Compiler;
import org.eclipse.jdt.internal.compiler.DefaultErrorHandlingPolicies;
import org.eclipse.jdt.internal.compiler.ICompilerRequestor;
import org.eclipse.jdt.internal.compiler.ast.Expression;
import org.eclipse.jdt.internal.compiler.ast.AllocationExpression;
import org.eclipse.jdt.internal.compiler.ast.Assignment;
import org.eclipse.jdt.internal.compiler.ast.Annotation;
import org.eclipse.jdt.internal.compiler.ast.ConstructorDeclaration;
import org.eclipse.jdt.internal.compiler.ast.FieldReference;
import org.eclipse.jdt.internal.compiler.ast.LambdaExpression;
import org.eclipse.jdt.internal.compiler.ast.Argument;
import org.eclipse.jdt.internal.compiler.ast.LocalDeclaration;
import org.eclipse.jdt.internal.compiler.ast.Literal;
import org.eclipse.jdt.internal.compiler.ast.MessageSend;
import org.eclipse.jdt.internal.compiler.ast.MethodDeclaration;
import org.eclipse.jdt.internal.compiler.ast.NameReference;
import org.eclipse.jdt.internal.compiler.ast.QualifiedNameReference;
import org.eclipse.jdt.internal.compiler.ast.ReferenceExpression;
import org.eclipse.jdt.internal.compiler.ast.ReturnStatement;
import org.eclipse.jdt.internal.compiler.ast.ThisReference;
import org.eclipse.jdt.internal.compiler.ast.TypeDeclaration;
import org.eclipse.jdt.internal.compiler.env.ICompilationUnit;
import org.eclipse.jdt.internal.compiler.impl.CompilerOptions;
import org.eclipse.jdt.internal.compiler.lookup.BlockScope;
import org.eclipse.jdt.internal.compiler.problem.DefaultProblemFactory;
import org.eclipse.jdt.internal.compiler.problem.ProblemReporter;
import org.neo4j.graphdb.Label;
import org.neo4j.graphdb.Node;
import org.neo4j.graphdb.Transaction;
import m40code.engine.chanzi.ChanziProjectScanner;
import m40code.engine.chanzi.graph.GraphSchema;
import m40code.engine.chanzi.sources.FrameworkSourceCatalog;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public class ChanziJavaGraphBuilder {

    public int buildJava(Transaction tx, List<ChanziProjectScanner.SourceFile> javaFiles) {
        return buildJava(tx, javaFiles, null);
    }

    public int buildJava(Transaction tx, List<ChanziProjectScanner.SourceFile> javaFiles, ChanziXmlGraphBuilder.BuildHints xmlHints) {
        if (javaFiles == null || javaFiles.isEmpty()) {
            return 0;
        }

        ChanziXmlGraphBuilder.BuildHints mergedHints = ChanziXmlGraphBuilder.BuildHints.merge(xmlHints, buildMybatisAnnotationHints(javaFiles));

        int created = 0;
        for (ChanziProjectScanner.SourceFile f : javaFiles) {
            byte[] bytes = f.readBytes();
            if (bytes == null || bytes.length == 0) {
                continue;
            }

            String src;
            try {
                src = new String(bytes, StandardCharsets.UTF_8);
            } catch (Exception e) {
                continue;
            }

            try {
                created += buildJavaFile(tx, f.getDisplayPath(), f.getFileName(), src, mergedHints);
            } catch (Exception e) {
                log.warn("Build java graph failed for {}: {}", f.getDisplayPath(), e.getMessage());
            }
        }

        return created;
    }

    private static ChanziXmlGraphBuilder.BuildHints buildMybatisAnnotationHints(List<ChanziProjectScanner.SourceFile> javaFiles) {
        ChanziXmlGraphBuilder.BuildHints hints = new ChanziXmlGraphBuilder.BuildHints();
        if (javaFiles == null || javaFiles.isEmpty()) {
            return hints;
        }

        Map<String, String> fileBySimpleClass = new HashMap<>();
        for (ChanziProjectScanner.SourceFile f : javaFiles) {
            try {
                byte[] bytes = f.readBytes();
                if (bytes == null || bytes.length == 0) {
                    continue;
                }
                String src = new String(bytes, StandardCharsets.UTF_8);
                Matcher m = Pattern.compile("\\bclass\\s+([A-Za-z_][A-Za-z0-9_]*)\\b").matcher(src);
                while (m.find()) {
                    String n = m.group(1);
                    if (n != null && !n.isBlank()) {
                        fileBySimpleClass.put(n, src);
                    }
                }
            } catch (Exception ignore) {
            }
        }

        Pattern ann = Pattern.compile("@(?:(?:Select|Update|Insert|Delete)Provider|Select|Update|Insert|Delete)\\b(?s).*?\\)");
        Pattern mapperMethod = Pattern.compile("\\b([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^;{]*\\)\\s*;");

        for (ChanziProjectScanner.SourceFile f : javaFiles) {
            byte[] bytes = f.readBytes();
            if (bytes == null || bytes.length == 0) {
                continue;
            }

            String src;
            try {
                src = new String(bytes, StandardCharsets.UTF_8);
            } catch (Exception e) {
                continue;
            }

            Matcher type = Pattern.compile("\\binterface\\s+([A-Za-z_][A-Za-z0-9_]*)\\b").matcher(src);
            while (type.find()) {
                String iface = type.group(1);
                if (iface == null || iface.isBlank()) {
                    continue;
                }

                String afterIface = src.substring(type.end());
                Matcher mth = mapperMethod.matcher(afterIface);
                while (mth.find()) {
                    String methodName = mth.group(1);
                    if (methodName == null || methodName.isBlank()) {
                        continue;
                    }

                    int start = Math.max(0, type.end() + mth.start() - 400);
                    int end = Math.min(src.length(), type.end() + mth.start() + 400);
                    String window = src.substring(start, end);

                    Matcher am = ann.matcher(window);
                    while (am.find()) {
                        String a = am.group();
                        if (a == null || a.isBlank()) {
                            continue;
                        }

                        boolean unsafe = containsDollarSqlInAnnotation(a, fileBySimpleClass);
                        if (unsafe) {
                            hints.addMethodArgLabel(iface, methodName, GraphSchema.Labels.MYBATIS_ANNOTATION_UNSAFE_ARG);
                        }
                    }
                }
            }
        }

        return hints;
    }

    private static boolean containsDollarSqlInAnnotation(String annotationText, Map<String, String> fileBySimpleClass) {
        if (annotationText == null || annotationText.isBlank()) {
            return false;
        }

        String a = annotationText;
        if (a.contains("${")) {
            return true;
        }

        Matcher provider = Pattern.compile("@(?:Select|Update|Insert|Delete)Provider(?s).*?type\\s*=\\s*([A-Za-z0-9_$.]+)\\.class(?s).*?method\\s*=\\s*\\\"([^\\\"]+)\\\"").matcher(a);
        if (provider.find()) {
            String type = provider.group(1);
            String method = provider.group(2);
            if (type != null && method != null) {
                int idx = type.lastIndexOf('.');
                String simple = idx >= 0 ? type.substring(idx + 1) : type;
                String providerSrc = fileBySimpleClass.get(simple);
                if (providerSrc != null && providerSrc.contains(method) && providerSrc.contains("${")) {
                    return true;
                }
            }
        }

        return false;
    }

    private int buildJavaFile(Transaction tx, String filePath, String fileName, String src, ChanziXmlGraphBuilder.BuildHints xmlHints) {
        EcjCompilationUnit unit = new EcjCompilationUnit(src.toCharArray(), filePath);

        String javaHome = System.getProperty("java.home");
        org.eclipse.jdt.internal.compiler.batch.FileSystem environment = new org.eclipse.jdt.internal.compiler.batch.FileSystem(
            javaHome == null ? new String[0] : new String[]{javaHome},
            new String[0],
            "UTF-8"
        );

        CompilerOptions options = new CompilerOptions();
        options.complianceLevel = org.eclipse.jdt.internal.compiler.classfmt.ClassFileConstants.JDK17;
        options.sourceLevel = org.eclipse.jdt.internal.compiler.classfmt.ClassFileConstants.JDK17;
        options.targetJDK = org.eclipse.jdt.internal.compiler.classfmt.ClassFileConstants.JDK17;
        options.parseLiteralExpressionsAsConstants = true;

        ProblemReporter problemReporter = new ProblemReporter(
            DefaultErrorHandlingPolicies.proceedWithAllProblems(),
            options,
            new DefaultProblemFactory(Locale.ROOT)
        );

        ICompilerRequestor requestor = result -> {
        };

        CapturingCompiler compiler = new CapturingCompiler(
            environment,
            DefaultErrorHandlingPolicies.proceedWithAllProblems(),
            options,
            requestor,
            new DefaultProblemFactory(Locale.ROOT),
            tx,
            filePath,
            fileName,
            src,
            xmlHints
        );

        try {
            compiler.compile(new ICompilationUnit[]{unit});
        } finally {
            environment.cleanup();
        }

        int createdExtra = createHeuristicFunctionalNodes(tx, filePath, fileName, src);
        if (createdExtra > 0) {
            for (int i = 0; i < createdExtra; i++) {
                compiler.incCreated();
            }
        }
        return compiler.getCreatedCount();
    }

    private static int createHeuristicFunctionalNodes(Transaction tx, String filePath, String fileName, String src) {
        if (src == null || src.isBlank()) {
            return 0;
        }

        int created = 0;
        String[] lines = src.split("\\R", -1);
        int limit = Math.min(lines.length, 2000);

        for (int i = 0; i < limit && created < 100; i++) {
            String line = lines[i];
            if (line == null) {
                continue;
            }

            int lambdaIdx = line.indexOf("->");
            if (lambdaIdx >= 0) {
                Node n = tx.createNode(Label.label(GraphSchema.Labels.LAMBDA));
                n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, i + 1);
                created++;
            }

            int mrIdx = line.indexOf("::");
            if (mrIdx >= 0) {
                Node n = tx.createNode(Label.label(GraphSchema.Labels.METHOD_REFERENCE));
                n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, i + 1);

                String left = line.substring(0, mrIdx).trim();
                String right = line.substring(mrIdx + 2).trim();
                String recv = lastToken(left);
                String sel = firstToken(right);
                if (!recv.isBlank()) {
                    n.setProperty(GraphSchema.Props.RECEIVER_TYPES, new String[]{recv});
                }
                if (!sel.isBlank()) {
                    n.setProperty(GraphSchema.Props.SELECTORS, new String[]{sel});
                }

                created++;
            }
        }

        return created;
    }

    private static String lastToken(String s) {
        if (s == null || s.isBlank()) {
            return "";
        }
        String[] parts = s.split("[^A-Za-z0-9_$.]+", -1);
        for (int i = parts.length - 1; i >= 0; i--) {
            String p = parts[i];
            if (p != null && !p.isBlank()) {
                int dot = p.lastIndexOf('.');
                return dot >= 0 ? p.substring(dot + 1) : p;
            }
        }
        return "";
    }

    private static String firstToken(String s) {
        if (s == null || s.isBlank()) {
            return "";
        }
        String[] parts = s.split("[^A-Za-z0-9_]+", -1);
        for (String p : parts) {
            if (p != null && !p.isBlank()) {
                return p;
            }
        }
        return "";
    }

    static class CapturingCompiler extends Compiler {

        private final Transaction tx;
        private final String filePath;
        private final String fileName;
        private final String src;
        private final ChanziXmlGraphBuilder.BuildHints xmlHints;

        private int createdCount;

        private final Map<Integer, Node> nodeCache = new HashMap<>();

        public CapturingCompiler(
            org.eclipse.jdt.internal.compiler.env.INameEnvironment environment,
            org.eclipse.jdt.internal.compiler.IErrorHandlingPolicy policy,
            CompilerOptions options,
            ICompilerRequestor requestor,
            org.eclipse.jdt.internal.compiler.IProblemFactory problemFactory,
            Transaction tx,
            String filePath,
            String fileName,
            String src,
            ChanziXmlGraphBuilder.BuildHints xmlHints
        ) {
            super(environment, policy, options, requestor, problemFactory);
            this.tx = tx;
            this.filePath = filePath;
            this.fileName = fileName;
            this.src = src;
            this.xmlHints = xmlHints;
        }

        @Override
        public void process(org.eclipse.jdt.internal.compiler.ast.CompilationUnitDeclaration unit, int unitIndex) {
            try {
                CallArgVisitor visitor = new CallArgVisitor(tx, filePath, fileName, src, this, this.xmlHints);
                unit.traverse(visitor, unit.scope, false);
                super.process(unit, unitIndex);
                unit.traverse(visitor, unit.scope, false);
            } catch (Exception ignore) {
                super.process(unit, unitIndex);
            }
        }

        int getCreatedCount() {
            return createdCount;
        }

        void incCreated() {
            createdCount++;
        }

        Node getCached(int key) {
            return nodeCache.get(key);
        }

        void cache(int key, Node node) {
            nodeCache.put(key, node);
        }
    }

    static class CallArgVisitor extends ASTVisitor {

        private final Transaction tx;
        private final String filePath;
        private final String fileName;
        private final String src;
        private final CapturingCompiler owner;
        private final ChanziXmlGraphBuilder.BuildHints xmlHints;

        private final ArrayDeque<Map<String, Node>> varLastValueStack = new ArrayDeque<>();

        private final ArrayDeque<FrameworkSourceCatalog.TypeInfo> typeInfoStack = new ArrayDeque<>();

        private final ArrayDeque<String[]> classAnnotationsStack = new ArrayDeque<>();

        private final ArrayDeque<String> methodNameStack = new ArrayDeque<>();
        private final ArrayDeque<String> methodReturnTypeStack = new ArrayDeque<>();
        private final ArrayDeque<String[]> methodAnnotationsStack = new ArrayDeque<>();

        CallArgVisitor(Transaction tx, String filePath, String fileName, String src, CapturingCompiler owner, ChanziXmlGraphBuilder.BuildHints xmlHints) {
            this.tx = tx;
            this.filePath = filePath;
            this.fileName = fileName;
            this.src = src;
            this.owner = owner;
            this.xmlHints = xmlHints;
            this.varLastValueStack.push(new HashMap<>());
            this.typeInfoStack.push(FrameworkSourceCatalog.TypeInfo.empty());
            this.classAnnotationsStack.push(new String[0]);
            this.methodNameStack.push("");
            this.methodReturnTypeStack.push("");
            this.methodAnnotationsStack.push(new String[0]);
        }

        @Override
        public boolean visit(TypeDeclaration typeDeclaration, org.eclipse.jdt.internal.compiler.lookup.ClassScope scope) {
            return enterType(typeDeclaration);
        }

        @Override
        public boolean visit(TypeDeclaration typeDeclaration, org.eclipse.jdt.internal.compiler.lookup.CompilationUnitScope scope) {
            return enterType(typeDeclaration);
        }

        @Override
        public void endVisit(TypeDeclaration typeDeclaration, org.eclipse.jdt.internal.compiler.lookup.ClassScope scope) {
            exitType();
        }

        @Override
        public void endVisit(TypeDeclaration typeDeclaration, org.eclipse.jdt.internal.compiler.lookup.CompilationUnitScope scope) {
            exitType();
        }

        private boolean enterType(TypeDeclaration typeDeclaration) {
            String name = typeDeclaration == null || typeDeclaration.name == null ? "" : new String(typeDeclaration.name);
            boolean webXmlServlet = xmlHints != null && (xmlHints.webXmlServletClasses.contains(name));
            boolean webXmlFilter = xmlHints != null && (xmlHints.webXmlFilterClasses.contains(name));
            FrameworkSourceCatalog.TypeInfo info = FrameworkSourceCatalog.typeInfo(
                name,
                typeDeclaration == null ? null : typeDeclaration.superclass,
                typeDeclaration == null ? null : typeDeclaration.superInterfaces,
                typeDeclaration == null ? null : typeDeclaration.annotations,
                webXmlServlet,
                webXmlFilter
            );

            List<String> heuristicAnns = heuristicAnnotationNames(src, typeDeclaration == null ? -1 : typeDeclaration.sourceStart);
            if ((info.annotations() == null || info.annotations().isEmpty()) && !heuristicAnns.isEmpty()) {
                info = FrameworkSourceCatalog.typeInfoFromStrings(info.name(), info.superclass(), info.interfaces(), heuristicAnns, webXmlServlet, webXmlFilter);
            }

             String[] classAnns = toSimpleNames(info.annotations());
             classAnnotationsStack.push(classAnns);

             String srcWindow = "";
             try {
                 int s = Math.max(0, typeDeclaration == null ? 0 : typeDeclaration.sourceStart);
                 int e = Math.min(src.length(), typeDeclaration == null ? src.length() : typeDeclaration.sourceEnd + 1);
                 if (e > s) {
                     srcWindow = src.substring(s, e);
                 }
             } catch (Exception ignore) {
             }



             typeInfoStack.push(info);
             return true;
        }

        private void exitType() {
            if (typeInfoStack.size() > 1) {
                typeInfoStack.pop();
            }
            if (classAnnotationsStack.size() > 1) {
                classAnnotationsStack.pop();
            }
        }

        @Override
        public boolean visit(MethodDeclaration methodDeclaration, org.eclipse.jdt.internal.compiler.lookup.ClassScope scope) {
            varLastValueStack.push(new HashMap<>());

            String methodName = methodDeclaration == null || methodDeclaration.selector == null ? "" : new String(methodDeclaration.selector);
            methodNameStack.push(methodName);

            String returnType = "";
            try {
                if (methodDeclaration != null && methodDeclaration.returnType != null) {
                    char[] last = methodDeclaration.returnType.getLastToken();
                    returnType = last == null ? "" : new String(last);
                }
            } catch (Exception ignore) {
            }
            methodReturnTypeStack.push(returnType);

            methodAnnotationsStack.push(simpleAnnotationNames(methodDeclaration == null ? null : methodDeclaration.annotations));

            if (methodDeclaration != null) {
                FrameworkSourceCatalog.TypeInfo typeInfo = typeInfoStack.peek();
                Argument[] args = methodDeclaration.arguments;
                List<String> paramTypes = new java.util.ArrayList<>();
                if (args != null) {
                    for (Argument a : args) {
                        if (a == null || a.type == null) {
                            paramTypes.add("");
                            continue;
                        }
                        try {
                            char[] last = a.type.getLastToken();
                            paramTypes.add(last == null ? "" : new String(last));
                        } catch (Exception e) {
                            paramTypes.add("");
                        }
                    }
                }

                FrameworkSourceCatalog.MethodInfo methodInfo = FrameworkSourceCatalog.methodInfo(methodName, methodDeclaration.annotations, paramTypes);
                List<String> labels = FrameworkSourceCatalog.labelsForEntryPoint(typeInfo, methodInfo);

                String[] paramAnnotations = new String[0];
                if (args != null && args.length > 0) {
                    java.util.LinkedHashSet<String> anns = new java.util.LinkedHashSet<>();
                    for (Argument a : args) {
                        if (a == null) {
                            continue;
                        }
                        String[] names = simpleAnnotationNames(a.annotations);
                        for (String n : names) {
                            if (n != null && !n.isBlank()) {
                                anns.add(n);
                            }
                        }
                    }
                    if (!anns.isEmpty()) {
                        paramAnnotations = anns.toArray(new String[0]);
                    }
                }

                if (args != null && args.length > 0) {
                    for (int i = 0; i < args.length; i++) {
                        Argument a = args[i];
                        if (a == null) {
                            continue;
                        }
                        String[] anns = simpleAnnotationNames(a.annotations);
                        if (anns.length == 0) {
                            continue;
                        }

                        Node argNode = nodeForExpression(a);
                        Node mb = tx.createNode(Label.label(GraphSchema.Labels.METHOD_BINDING));
                        owner.incCreated();

                        mb.setProperty(GraphSchema.Props.METHOD, methodName);
                        mb.setProperty(GraphSchema.Props.PARAM_ANNOTATIONS, anns);
                        mb.setProperty(GraphSchema.Props.ARG_POSITION, i);

                        String paramType = "";
                        try {
                            if (a.type != null) {
                                char[] last = a.type.getLastToken();
                                paramType = last == null ? "" : new String(last);
                            }
                        } catch (Exception ignore) {
                        }
                        if (!paramType.isBlank()) {
                            mb.setProperty(GraphSchema.Props.TYPE, paramType);
                        }

                        mb.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                        mb.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                        mb.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, methodDeclaration.sourceStart));
                        mb.setProperty(GraphSchema.Props.SOURCE_START, methodDeclaration.sourceStart);
                        mb.setProperty(GraphSchema.Props.SOURCE_END, methodDeclaration.sourceEnd);

                        if (argNode != null && mb != argNode) {
                            mb.createRelationshipTo(argNode, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
                        }
                    }
                }

                Set<String> extraLabels = null;
                if (xmlHints != null) {
                    Map<String, Set<String>> byMethod = xmlHints.methodArgLabels.get(typeInfo.name());
                    if (byMethod != null) {
                        extraLabels = byMethod.get(methodName);
                    }
                }

                if ((args == null || args.length == 0) && !methodName.isBlank()) {
                    Node m = tx.createNode(Label.label(Argument.class.getSimpleName()));
                    owner.incCreated();

                    m.addLabel(Label.label(GraphSchema.Labels.ARGUMENT));
                    for (String l : labels) {
                        m.addLabel(Label.label(l));
                    }

                    m.setProperty(GraphSchema.Props.NAME, methodName);
                    m.setProperty(GraphSchema.Props.METHOD, methodName);
                    String[] classAnns = classAnnotationsStack.peek();
                    if (classAnns.length > 0) {
                        m.setProperty(GraphSchema.Props.CLASS_ANNOTATIONS, classAnns);
                    }
                    String[] methodAnns = methodAnnotationsStack.peek();
                    if (methodAnns != null && methodAnns.length > 0) {
                        m.setProperty(GraphSchema.Props.METHOD_ANNOTATIONS, methodAnns);
                    }
                    m.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                    m.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                    m.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, methodDeclaration.sourceStart));
                    m.setProperty(GraphSchema.Props.SOURCE_START, methodDeclaration.sourceStart);
                    m.setProperty(GraphSchema.Props.SOURCE_END, methodDeclaration.sourceEnd);
                }

                if (args == null) {
                    return true;
                }

                 for (Argument arg : args) {
                     Node argNode = nodeForExpression(arg);
                     if (argNode != null) {
                         argNode.addLabel(Label.label(GraphSchema.Labels.METHOD_ARG));
                         for (String l : labels) {
                             argNode.addLabel(Label.label(l));
                         }
 
                         if (extraLabels != null) {
                             for (String l : extraLabels) {
                                 argNode.addLabel(Label.label(l));
                             }
                         }
 
                          if (arg != null && arg.type != null) {
                              String typeText = "";
                              try {
                                  typeText = new String(arg.type.getLastToken());
                                  if (!typeText.isBlank()) {
                                      argNode.setProperty(GraphSchema.Props.TYPE, typeText);
                                  }
                              } catch (Exception ignore) {
                              }

                              if (!typeText.isBlank()) {
                                  try {
                                      String[] flat = flatArgsFromSameFileTypes(src, typeText);
                                      if (flat.length > 0) {
                                          argNode.setProperty(GraphSchema.Props.FLAT_ARGS, flat);
                                      }
                                  } catch (Exception ignore) {
                                  }
                              }
                          }

 
                         String varName = arg.name == null ? null : new String(arg.name);
                         if (varName != null && !varName.isBlank()) {
                             argNode.setProperty(GraphSchema.Props.NAME, varName);
                             currentVarLastValue().put(varName, argNode);
                         }
                     }
                 }
            }
            return true;
        }

        @Override
        public void endVisit(MethodDeclaration methodDeclaration, org.eclipse.jdt.internal.compiler.lookup.ClassScope scope) {
            if (varLastValueStack.size() > 1) {
                varLastValueStack.pop();
            }

            if (methodNameStack.size() > 1) {
                methodNameStack.pop();
            }
            if (methodReturnTypeStack.size() > 1) {
                methodReturnTypeStack.pop();
            }
            if (methodAnnotationsStack.size() > 1) {
                methodAnnotationsStack.pop();
            }
        }

        @Override
        public boolean visit(ConstructorDeclaration constructorDeclaration, org.eclipse.jdt.internal.compiler.lookup.ClassScope scope) {
            varLastValueStack.push(new HashMap<>());
            return true;
        }

        @Override
        public void endVisit(ConstructorDeclaration constructorDeclaration, org.eclipse.jdt.internal.compiler.lookup.ClassScope scope) {
            if (varLastValueStack.size() > 1) {
                varLastValueStack.pop();
            }
        }

        @Override
        public boolean visit(MessageSend messageSend, BlockScope scope) {
            Expression[] args = messageSend.arguments;
            if (args == null || args.length == 0) {
                return true;
            }

            for (int i = 0; i < args.length; i++) {
                Expression arg = args[i];
                if (arg == null) {
                    continue;
                }

                int cacheKey = arg.hashCode();
                Node n = owner.getCached(cacheKey);
                if (n == null) {
                    n = tx.createNode(Label.label(arg.getClass().getSimpleName()), Label.label(GraphSchema.Labels.CALL_ARG));
                    owner.cache(cacheKey, n);
                    owner.incCreated();
                }

                n.setProperty(GraphSchema.Props.ARG_POSITION, i);
                String selector = new String(messageSend.selector);
                setStringArrayProperty(n, GraphSchema.Props.SELECTORS, selector);
                n.setProperty(GraphSchema.Props.SELECTOR, selector);
                String receiverRaw = messageSend.receiver == null ? "" : String.valueOf(messageSend.receiver);
                setStringArrayProperty(n, GraphSchema.Props.RECEIVERS, receiverRaw);
                String receiverChain = receiverChainString(messageSend.receiver);
                if (!receiverChain.isBlank() && !receiverChain.equals(receiverRaw)) {
                    setStringArrayProperty(n, GraphSchema.Props.RECEIVERS, receiverChain);
                }

                int selectorStart;
                int selectorEnd;
                if (messageSend.receiver instanceof ThisReference && messageSend.receiver.sourceEnd == 0) {
                    selectorStart = messageSend.sourceStart;
                    selectorEnd = messageSend.sourceStart + messageSend.selector.length - 1;
                } else {
                    selectorStart = messageSend.receiver == null ? messageSend.sourceStart : messageSend.receiver.sourceEnd + 2;
                    selectorEnd = selectorStart + messageSend.selector.length - 1;
                }

                n.setProperty(GraphSchema.Props.SELECTOR_SOURCE_START, selectorStart);
                n.setProperty(GraphSchema.Props.SELECTOR_SOURCE_END, selectorEnd);


                String receiverType = receiverTypeString(messageSend);
                if (!receiverType.isBlank()) {
                    setStringArrayProperty(n, GraphSchema.Props.RECEIVER_TYPES, receiverType);

                    if (xmlHints != null) {
                        Set<String> extraLabels = null;
                        Map<String, Set<String>> byMethod = xmlHints.methodArgLabels.get(receiverType);
                        if (byMethod != null) {
                            extraLabels = byMethod.get(selector);
                        }

                        if (extraLabels != null) {
                            for (String l : extraLabels) {
                                if (l != null && !l.isBlank()) {
                                    n.addLabel(Label.label(l));
                                }
                            }
                        }
                    }
                }

                if (messageSend.resolvedType != null) {
                    setStringArrayProperty(n, GraphSchema.Props.RETURN_TYPES, new String(messageSend.resolvedType.sourceName()));
                }

                Node recvNode = nodeForExpression(messageSend.receiver);
                if (recvNode != null && recvNode != n) {
                    recvNode.createRelationshipTo(n, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
                }

                if (arg instanceof NameReference nameRef) {
                    String varName = CharOperation.toString(nameRef.getName());
                    n.setProperty(GraphSchema.Props.NAME, varName);
                    Node from = currentVarLastValue().get(varName);
                    if (from != null && from != n) {
                        from.createRelationshipTo(n, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
                    }
                } else if (arg instanceof Literal) {
                    n.setProperty(GraphSchema.Props.NAME, String.valueOf(arg));
                }

                n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, arg.sourceStart));
                n.setProperty(GraphSchema.Props.SOURCE_START, arg.sourceStart);
                n.setProperty(GraphSchema.Props.SOURCE_END, arg.sourceEnd);

                n.setProperty(GraphSchema.Props.HASHCODE, arg.hashCode());
                String code = safeSubstring(src, arg.sourceStart, arg.sourceEnd);
                if (!code.isBlank()) {
                    n.setProperty(GraphSchema.Props.CODE, code);
                }

                int startCol = 0;
                int endCol = 0;
                int endLine = lineAt(src, arg.sourceEnd);
                try {
                    int lineStart = src.lastIndexOf('\n', Math.max(0, arg.sourceStart));
                    lineStart = lineStart < 0 ? 0 : lineStart + 1;
                    startCol = Math.max(0, arg.sourceStart - lineStart);

                    int endLineStart = src.lastIndexOf('\n', Math.max(0, arg.sourceEnd));
                    endLineStart = endLineStart < 0 ? 0 : endLineStart + 1;
                    endCol = Math.max(0, arg.sourceEnd - endLineStart);
                } catch (Exception ignore) {
                }
                n.setProperty(GraphSchema.Props.START_COLUMN_NUMBER, startCol);
                n.setProperty(GraphSchema.Props.END_LINE_NUMBER, endLine);
                n.setProperty(GraphSchema.Props.END_COLUMN_NUMBER, endCol);
            }

            return true;
        }

        @Override
        public boolean visit(LocalDeclaration localDeclaration, BlockScope scope) {
            if (localDeclaration == null) {
                return true;
            }

            String varName = localDeclaration.name == null ? null : new String(localDeclaration.name);
            if (varName == null || varName.isBlank()) {
                return true;
            }

            Expression init = localDeclaration.initialization;
            if (init == null) {
                return true;
            }

            Node valueNode = nodeForExpression(init);
            if (valueNode != null) {
                currentVarLastValue().put(varName, valueNode);
            }

            return true;
        }

        @Override
        public boolean visit(ReturnStatement returnStatement, BlockScope scope) {
            if (returnStatement == null || returnStatement.expression == null) {
                return true;
            }

            Node n = nodeForExpression(returnStatement.expression);
            if (n != null) {
                n.addLabel(Label.label(GraphSchema.Labels.RETURN_ARG));

                String rt = methodReturnTypeStack.peek();
                if (rt != null && !rt.isBlank()) {
                    n.setProperty(GraphSchema.Props.TYPE, rt);
                }
            }

            return true;
        }

        @Override
        public boolean visit(Assignment assignment, BlockScope scope) {
            if (assignment == null || assignment.lhs == null || assignment.expression == null) {
                return true;
            }

             Node rhs = nodeForExpression(assignment.expression);
             Node lhs = nodeForExpression(assignment.lhs);
             if (rhs != null && lhs != null && rhs != lhs) {
                 rhs.createRelationshipTo(lhs, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
             }

             if (lhs != null) {
                 String rhsText = String.valueOf(assignment.expression);
                 if (rhsText != null && !rhsText.isBlank()) {
                     lhs.setProperty(GraphSchema.Props.ASSIGN_RIGHT, rhsText);
                 }
             }


            if (assignment.lhs instanceof NameReference nameRef) {
                String varName = CharOperation.toString(nameRef.getName());
                if (rhs != null) {
                    currentVarLastValue().put(varName, rhs);
                }
            } else if (assignment.lhs instanceof FieldReference fieldRef) {
                String key = fieldKey(fieldRef);
                if (key != null && rhs != null) {
                    currentVarLastValue().put(key, rhs);
                }
            }

            return true;
        }

        @Override
        public boolean visit(FieldReference fieldReference, BlockScope scope) {
            if (fieldReference == null) {
                return true;
            }

            String key = fieldKey(fieldReference);
            if (key == null) {
                return true;
            }

            Node last = currentVarLastValue().get(key);
            if (last == null) {
                return true;
            }

            Node fieldNode = nodeForExpression(fieldReference);
            if (fieldNode != null && last != fieldNode) {
                last.createRelationshipTo(fieldNode, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
            }

            return true;
        }

        @Override
        public boolean visit(AllocationExpression allocationExpression, BlockScope scope) {
            if (allocationExpression == null || allocationExpression.arguments == null) {
                return true;
            }

            String allocClass = "";
            String allocFullClass = "";
            try {
                if (allocationExpression.type != null) {
                    allocClass = new String(allocationExpression.type.getLastToken());
                    char[][] tn = allocationExpression.type.getTypeName();
                    if (tn != null && tn.length > 0) {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < tn.length; i++) {
                            if (tn[i] == null) {
                                continue;
                            }
                            if (sb.length() > 0) {
                                sb.append('.');
                            }
                            sb.append(new String(tn[i]));
                        }
                        allocFullClass = sb.toString();
                    }
                }
            } catch (Exception ignore) {
            }

            for (int i = 0; i < allocationExpression.arguments.length; i++) {
                Expression arg = allocationExpression.arguments[i];
                if (arg == null) {
                    continue;
                }

                int cacheKey = arg.hashCode();
                Node n = owner.getCached(cacheKey);
                if (n == null) {
                    n = tx.createNode(Label.label(arg.getClass().getSimpleName()), Label.label(GraphSchema.Labels.CALL_ARG), Label.label(GraphSchema.Labels.ALLOCATION_ARG));
                    owner.cache(cacheKey, n);
                    owner.incCreated();
                }

                n.addLabel(Label.label(GraphSchema.Labels.ALLOCATION_ARG));
                n.setProperty(GraphSchema.Props.ARG_POSITION, i);
                if (!allocClass.isBlank()) {
                    n.setProperty(GraphSchema.Props.ALLOCATION_CLASS_NAME, allocClass);
                }
                if (!allocFullClass.isBlank()) {
                    n.setProperty(GraphSchema.Props.ALLOCATION_FULL_CLASS_NAME, allocFullClass);
                }
                n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                n.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, arg.sourceStart));
                n.setProperty(GraphSchema.Props.SOURCE_START, arg.sourceStart);
                n.setProperty(GraphSchema.Props.SOURCE_END, arg.sourceEnd);

                n.setProperty(GraphSchema.Props.HASHCODE, arg.hashCode());
                String code = safeSubstring(src, arg.sourceStart, arg.sourceEnd);
                if (!code.isBlank()) {
                    n.setProperty(GraphSchema.Props.CODE, code);
                }

                int startCol = 0;
                int endCol = 0;
                int endLine = lineAt(src, arg.sourceEnd);
                try {
                    int lineStart = src.lastIndexOf('\n', Math.max(0, arg.sourceStart));
                    lineStart = lineStart < 0 ? 0 : lineStart + 1;
                    startCol = Math.max(0, arg.sourceStart - lineStart);

                    int endLineStart = src.lastIndexOf('\n', Math.max(0, arg.sourceEnd));
                    endLineStart = endLineStart < 0 ? 0 : endLineStart + 1;
                    endCol = Math.max(0, arg.sourceEnd - endLineStart);
                } catch (Exception ignore) {
                }
                n.setProperty(GraphSchema.Props.START_COLUMN_NUMBER, startCol);
                n.setProperty(GraphSchema.Props.END_LINE_NUMBER, endLine);
                n.setProperty(GraphSchema.Props.END_COLUMN_NUMBER, endCol);

                if (arg instanceof NameReference nameRef) {
                    String varName = CharOperation.toString(nameRef.getName());
                    Node from = currentVarLastValue().get(varName);
                    if (from != null && from != n) {
                        from.createRelationshipTo(n, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
                    }
                }
            }

            return true;
        }

        @Override
        public boolean visit(LambdaExpression lambdaExpression, BlockScope scope) {
            if (lambdaExpression == null) {
                return true;
            }

            int key = lambdaExpression.hashCode();
            Node lambdaNode = owner.getCached(key);
            if (lambdaNode == null) {
                lambdaNode = tx.createNode(Label.label(GraphSchema.Labels.LAMBDA));
                owner.cache(key, lambdaNode);
                owner.incCreated();
            }
            lambdaNode.addLabel(Label.label(GraphSchema.Labels.LAMBDA));
            lambdaNode.setProperty(GraphSchema.Props.FILE_PATH, filePath);
            lambdaNode.setProperty(GraphSchema.Props.FILE_NAME, fileName);
            lambdaNode.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, lambdaExpression.sourceStart));
            lambdaNode.setProperty(GraphSchema.Props.SOURCE_START, lambdaExpression.sourceStart);
            lambdaNode.setProperty(GraphSchema.Props.SOURCE_END, lambdaExpression.sourceEnd);

            if (lambdaExpression.arguments != null) {
                for (Argument arg : lambdaExpression.arguments) {
                    Node argNode = nodeForExpression(arg);
                    if (argNode != null) {
                        argNode.createRelationshipTo(lambdaNode, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.LAMBDA_PARAM));
                    }
                }
            }

            boolean anyCapture = false;
            if (lambdaExpression.outerLocalVariables != null) {
                for (org.eclipse.jdt.internal.compiler.lookup.SyntheticArgumentBinding b : lambdaExpression.outerLocalVariables) {
                    if (b == null || b.actualOuterLocalVariable == null || b.actualOuterLocalVariable.name == null) {
                        continue;
                    }

                    String rawName = new String(b.actualOuterLocalVariable.name);
                    String name = stripCapturePrefix(rawName);
                    Node from = currentVarLastValue().get(rawName);
                    if (from == null && !name.equals(rawName)) {
                        from = currentVarLastValue().get(name);
                    }
                    if (from != null && from != lambdaNode) {
                        from.createRelationshipTo(lambdaNode, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.LAMBDA_CAPTURE));
                        anyCapture = true;
                        continue;
                    }

                    Node captured = tx.createNode(Label.label(GraphSchema.Labels.CALL_ARG));
                    captured.setProperty(GraphSchema.Props.NAME, name);
                    captured.setProperty(GraphSchema.Props.FILE_PATH, filePath);
                    captured.setProperty(GraphSchema.Props.FILE_NAME, fileName);
                    captured.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, lambdaExpression.sourceStart));
                    owner.incCreated();
                    captured.createRelationshipTo(lambdaNode, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.LAMBDA_CAPTURE));
                    anyCapture = true;
                }
            }

            if (!anyCapture) {
                Set<String> paramNames = new LinkedHashSet<>();
                if (lambdaExpression.arguments != null) {
                    for (Argument a : lambdaExpression.arguments) {
                        if (a == null || a.name == null) {
                            continue;
                        }
                        String n = new String(a.name);
                        if (!n.isBlank()) {
                            paramNames.add(n);
                        }
                    }
                }

                String snippet = safeSubstring(src, lambdaExpression.sourceStart, lambdaExpression.sourceEnd);
                if (!snippet.isBlank()) {
                    for (Map.Entry<String, Node> e : currentVarLastValue().entrySet()) {
                        String var = e.getKey();
                        Node from = e.getValue();
                        if (var == null || var.isBlank() || from == null || from == lambdaNode || paramNames.contains(var)) {
                            continue;
                        }
                        if (containsIdentifier(snippet, var)) {
                            from.createRelationshipTo(lambdaNode, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.LAMBDA_CAPTURE));
                        }
                    }
                }
            }

            return true;
        }

        @Override
        public boolean visit(ReferenceExpression referenceExpression, BlockScope scope) {
            if (referenceExpression == null) {
                return true;
            }

            int key = referenceExpression.hashCode();
            Node mr = owner.getCached(key);
            if (mr == null) {
                mr = tx.createNode(Label.label(GraphSchema.Labels.METHOD_REFERENCE));
                owner.cache(key, mr);
                owner.incCreated();
            }
            mr.addLabel(Label.label(GraphSchema.Labels.METHOD_REFERENCE));

            if (referenceExpression.selector != null) {
                String selector = new String(referenceExpression.selector);
                setStringArrayProperty(mr, GraphSchema.Props.SELECTORS, selector);
                mr.setProperty(GraphSchema.Props.SELECTOR, selector);

                int selectorStart = -1;
                int selectorEnd = -1;
                try {
                    String snippet = safeSubstring(src, referenceExpression.sourceStart, referenceExpression.sourceEnd);
                    if (!snippet.isBlank()) {
                        int idx = snippet.indexOf(selector);
                        if (idx >= 0) {
                            selectorStart = referenceExpression.sourceStart + idx;
                            selectorEnd = selectorStart + selector.length() - 1;
                        }
                    }
                } catch (Exception ignore) {
                }

                if (selectorStart >= 0) {
                    mr.setProperty(GraphSchema.Props.SELECTOR_SOURCE_START, selectorStart);
                    mr.setProperty(GraphSchema.Props.SELECTOR_SOURCE_END, selectorEnd);
                }
            }
            if (referenceExpression.receiverType != null) {
                setStringArrayProperty(mr, GraphSchema.Props.RECEIVER_TYPES, new String(referenceExpression.receiverType.sourceName()));
            }
            if (referenceExpression.lhs != null) {
                setStringArrayProperty(mr, GraphSchema.Props.RECEIVERS, String.valueOf(referenceExpression.lhs));
            }
            mr.setProperty(GraphSchema.Props.FILE_PATH, filePath);
            mr.setProperty(GraphSchema.Props.FILE_NAME, fileName);
            mr.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, referenceExpression.sourceStart));
            mr.setProperty(GraphSchema.Props.SOURCE_START, referenceExpression.sourceStart);
            mr.setProperty(GraphSchema.Props.SOURCE_END, referenceExpression.sourceEnd);

            if (referenceExpression.lhs != null) {
                Node lhs = nodeForExpression(referenceExpression.lhs);
                if (lhs != null && lhs != mr) {
                    lhs.createRelationshipTo(mr, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
                }

                if (referenceExpression.lhs instanceof NameReference nameRef) {
                    String var = CharOperation.toString(nameRef.getName());
                    Node from = currentVarLastValue().get(var);
                    if (from != null && from != mr) {
                        from.createRelationshipTo(mr, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
                    }
                }
            }

            try {
                if (referenceExpression.receiverVariable != null && referenceExpression.receiverVariable.name != null) {
                    String rawName = new String(referenceExpression.receiverVariable.name);
                    String name = stripCapturePrefix(rawName);
                    Node from = currentVarLastValue().get(rawName);
                    if (from == null && !name.equals(rawName)) {
                        from = currentVarLastValue().get(name);
                    }
                    if (from != null && from != mr) {
                        from.createRelationshipTo(mr, org.neo4j.graphdb.RelationshipType.withName(GraphSchema.Rels.FLOW));
                    }
                }
            } catch (Exception ignore) {
            }

            return true;
        }

        private Map<String, Node> currentVarLastValue() {
            Map<String, Node> m = varLastValueStack.peek();
            return m == null ? new HashMap<>() : m;
        }

        private static String fieldKey(FieldReference fieldRef) {
            try {
                String recv = fieldRef.receiver == null ? "" : String.valueOf(fieldRef.receiver);
                String name = fieldRef.token == null ? "" : new String(fieldRef.token);
                if (name.isBlank()) {
                    return null;
                }
                return recv + "." + name;
            } catch (Exception e) {
                return null;
            }
        }

        private Node nodeForExpression(org.eclipse.jdt.internal.compiler.ast.ASTNode expr) {
            if (expr == null) {
                return null;
            }

            int key = expr.hashCode();
            Node cached = owner.getCached(key);
            if (cached != null) {
                return cached;
            }

            Node n = tx.createNode(Label.label(expr.getClass().getSimpleName()));
            owner.cache(key, n);
            owner.incCreated();

            if (expr instanceof NameReference nameRef) {
                n.setProperty(GraphSchema.Props.NAME, CharOperation.toString(nameRef.getName()));
            } else if (expr instanceof Literal) {
                n.setProperty(GraphSchema.Props.NAME, String.valueOf(expr));
            } else if (expr instanceof FieldReference fieldRef) {
                try {
                    n.setProperty(GraphSchema.Props.NAME, fieldRef.token == null ? "" : new String(fieldRef.token));
                } catch (Exception ignore) {
                }
            } else if (expr instanceof Argument arg) {
                n.addLabel(Label.label(GraphSchema.Labels.ARGUMENT));
                try {
                    n.setProperty(GraphSchema.Props.NAME, arg.name == null ? "" : new String(arg.name));
                    if (arg.type != null) {
                        char[] last = arg.type.getLastToken();
                        String t = last == null ? "" : new String(last);
                        n.setProperty(GraphSchema.Props.TYPE, t);
                    }

                    String methodName = methodNameStack.peek();
                    if (methodName != null && !methodName.isBlank()) {
                        n.setProperty(GraphSchema.Props.METHOD, methodName);
                    }

                    String[] classAnns = classAnnotationsStack.peek();
                    if (classAnns != null && classAnns.length > 0) {
                        n.setProperty(GraphSchema.Props.CLASS_ANNOTATIONS, classAnns);
                    }

                    String[] methodAnns = methodAnnotationsStack.peek();
                    if (methodAnns != null && methodAnns.length > 0) {
                        n.setProperty(GraphSchema.Props.METHOD_ANNOTATIONS, methodAnns);
                    }
                } catch (Exception ignore) {
                }
            }

             n.setProperty(GraphSchema.Props.FILE_PATH, filePath);
             n.setProperty(GraphSchema.Props.FILE_NAME, fileName);
             n.setProperty(GraphSchema.Props.START_LINE_NUMBER, lineAt(src, expr.sourceStart));
             n.setProperty(GraphSchema.Props.SOURCE_START, expr.sourceStart);
             n.setProperty(GraphSchema.Props.SOURCE_END, expr.sourceEnd);

             n.setProperty(GraphSchema.Props.HASHCODE, expr.hashCode());
             String code = safeSubstring(src, expr.sourceStart, expr.sourceEnd);
             if (!code.isBlank()) {
                 n.setProperty(GraphSchema.Props.CODE, code);
             }

             int startCol = 0;
             int endCol = 0;
             int endLine = lineAt(src, expr.sourceEnd);
             try {
                 int lineStart = src.lastIndexOf('\n', Math.max(0, expr.sourceStart));
                 lineStart = lineStart < 0 ? 0 : lineStart + 1;
                 startCol = Math.max(0, expr.sourceStart - lineStart);

                 int endLineStart = src.lastIndexOf('\n', Math.max(0, expr.sourceEnd));
                 endLineStart = endLineStart < 0 ? 0 : endLineStart + 1;
                 endCol = Math.max(0, expr.sourceEnd - endLineStart);
             } catch (Exception ignore) {
             }
             n.setProperty(GraphSchema.Props.START_COLUMN_NUMBER, startCol);
             n.setProperty(GraphSchema.Props.END_LINE_NUMBER, endLine);
             n.setProperty(GraphSchema.Props.END_COLUMN_NUMBER, endCol);

             return n;
        }

        private static String[] simpleAnnotationNames(Annotation[] annotations) {
            if (annotations == null || annotations.length == 0) {
                return new String[0];
            }
            LinkedHashSet<String> out = new LinkedHashSet<>();
            for (Annotation a : annotations) {
                if (a == null) {
                    continue;
                }
                try {
                    String t = "";
                    if (a.type != null) {
                        char[][] tokens = a.type.getTypeName();
                        if (tokens != null && tokens.length > 0 && tokens[tokens.length - 1] != null) {
                            t = new String(tokens[tokens.length - 1]);
                        } else {
                            char[] last = a.type.getLastToken();
                            t = last == null ? "" : new String(last);
                        }
                    } else {
                        t = parseAnnotationFromToString(String.valueOf(a));
                        int idx = t.lastIndexOf('.');
                        t = idx >= 0 ? t.substring(idx + 1) : t;
                    }
                    if (t != null && !t.isBlank()) {
                        out.add(t);
                    }
                } catch (Exception ignore) {
                }
            }
            return out.toArray(new String[0]);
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

        private static String[] toSimpleNames(List<String> names) {
            if (names == null || names.isEmpty()) {
                return new String[0];
            }
            LinkedHashSet<String> out = new LinkedHashSet<>();
            for (String s : names) {
                if (s == null || s.isBlank()) {
                    continue;
                }
                int idx = s.lastIndexOf('.');
                String simple = idx >= 0 ? s.substring(idx + 1) : s;
                if (!simple.isBlank()) {
                    out.add(simple);
                }
            }
            return out.toArray(new String[0]);
        }

        private static String stripCapturePrefix(String s) {
            if (s == null || s.isBlank()) {
                return "";
            }
            if (s.startsWith("val$")) {
                return s.substring(4);
            }
            if (s.startsWith("arg$")) {
                return s.substring(4);
            }
            return s;
        }

        private static String safeSubstring(String src, int start, int end) {
            if (src == null || src.isBlank() || start < 0 || end < 0) {
                return "";
            }
            int s = Math.min(Math.max(0, start), src.length());
            int e = Math.min(Math.max(0, end + 1), src.length());
            if (e <= s) {
                return "";
            }
            return src.substring(s, e);
        }

        private static boolean containsIdentifier(String src, String ident) {
            if (src == null || src.isBlank() || ident == null || ident.isBlank()) {
                return false;
            }
            Pattern p = Pattern.compile("\\b" + Pattern.quote(ident) + "\\b");
            return p.matcher(src).find();
        }

        private static List<String> heuristicAnnotationNames(String src, int sourceStart) {
            if (src == null || src.isBlank() || sourceStart < 0) {
                return List.of();
            }
            int start = Math.max(0, sourceStart - 600);
            int end = Math.min(src.length(), sourceStart + 200);
            if (end <= start) {
                return List.of();
            }

            String window = src.substring(start, end);
            Pattern p = Pattern.compile("@([A-Za-z0-9_$.]+)");
            Matcher m = p.matcher(window);
            LinkedHashSet<String> out = new LinkedHashSet<>();
            while (m.find()) {
                String name = m.group(1);
                if (name != null && !name.isBlank()) {
                    out.add(name);
                }
            }
            return List.copyOf(out);
        }

        private static String[] flatArgsFromSameFileTypes(String src, String typeName) {
            if (src == null || src.isBlank() || typeName == null || typeName.isBlank()) {
                return new String[0];
            }

            int idx = src.indexOf("class " + typeName);
            if (idx < 0) {
                idx = src.indexOf("class\t" + typeName);
            }
            if (idx < 0) {
                idx = src.indexOf("class\n" + typeName);
            }
            if (idx < 0) {
                return new String[0];
            }

            int brace = src.indexOf('{', idx);
            if (brace < 0) {
                return new String[0];
            }

            int depth = 0;
            int end = -1;
            for (int i = brace; i < src.length(); i++) {
                char c = src.charAt(i);
                if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        end = i;
                        break;
                    }
                }
            }
            if (end < 0 || end <= brace + 1) {
                return new String[0];
            }

            String body = src.substring(brace + 1, end);
            if (body.isBlank()) {
                return new String[0];
            }

            LinkedHashSet<String> out = new LinkedHashSet<>();

            String[] parts = body.split(";", -1);
            for (String part : parts) {
                if (part == null) {
                    continue;
                }
                String stmt = part.trim();
                if (stmt.isEmpty()) {
                    continue;
                }

                if (stmt.contains("(")) {
                    continue;
                }
                if (stmt.contains(" class ") || stmt.startsWith("class ")) {
                    continue;
                }
                if (stmt.startsWith("@")) {
                    continue;
                }

                int eq = stmt.indexOf('=');
                String left = eq >= 0 ? stmt.substring(0, eq).trim() : stmt;
                if (left.isEmpty()) {
                    continue;
                }

                String[] decls = left.split(",", -1);
                for (int i = 0; i < decls.length; i++) {
                    String d = decls[i] == null ? "" : decls[i].trim();
                    if (d.isEmpty()) {
                        continue;
                    }

                    if (i == 0) {
                        String[] toks = d.split("\\s+", -1);
                        if (toks.length < 2) {
                            continue;
                        }
                        String name = toks[toks.length - 1].trim();
                        if (!name.isEmpty() && Character.isJavaIdentifierStart(name.charAt(0))) {
                            out.add(name);
                        }
                    } else {
                        String name = d.trim();
                        if (!name.isEmpty() && Character.isJavaIdentifierStart(name.charAt(0))) {
                            out.add(name);
                        }
                    }
                }
            }

            return out.toArray(new String[0]);

        }

        private static String receiverTypeString(MessageSend messageSend) {
            try {
                if (messageSend.receiver != null && messageSend.receiver.resolvedType != null) {
                    return new String(messageSend.receiver.resolvedType.sourceName());
                }

                if (messageSend.receiver instanceof MessageSend recvSend) {
                    if (recvSend.binding != null && recvSend.binding.returnType != null) {
                        return new String(recvSend.binding.returnType.sourceName());
                    }
                }
            } catch (Exception ignore) {
            }

            return "";
        }

        private static String receiverChainString(Expression expr) {
            if (expr == null) {
                return "";
            }

            if (expr instanceof NameReference nameRef) {
                String s = String.valueOf(nameRef);
                return s == null ? "" : s;
            }

            if (expr instanceof FieldReference fieldRef) {
                String recv = receiverChainString(fieldRef.receiver);
                String token = fieldRef.token == null ? "" : new String(fieldRef.token);
                if (token.isBlank()) {
                    return recv;
                }
                if (recv.isBlank()) {
                    return token;
                }
                return recv + "." + token;
            }

            if (expr instanceof MessageSend ms) {
                String recv = receiverChainString(ms.receiver);
                String sel = ms.selector == null ? "" : new String(ms.selector);
                if (sel.isBlank()) {
                    return recv;
                }
                String call = sel + "()";
                if (recv.isBlank()) {
                    return call;
                }
                return recv + "." + call;
            }

            String s = String.valueOf(expr);
            return s == null ? "" : s;
        }


        private static void setStringArrayProperty(Node node, String key, String value) {
            if (value == null || value.isBlank()) {
                return;
            }

            LinkedHashSet<String> set = new LinkedHashSet<>();
            try {
                Object existing = node.getProperty(key);
                if (existing instanceof String[] arr) {
                    for (String s : arr) {
                        if (s != null && !s.isBlank()) {
                            set.add(s);
                        }
                    }
                }
            } catch (Exception ignore) {
            }
            set.add(value);
            node.setProperty(key, set.toArray(new String[0]));
        }

        private static int lineAt(String src, int pos) {
            if (src == null || src.isEmpty() || pos <= 0) {
                return 1;
            }

            int limit = Math.min(pos, src.length());
            int line = 1;
            for (int i = 0; i < limit; i++) {
                if (src.charAt(i) == '\n') {
                    line++;
                }
            }
            return line;
        }
    }

    static class EcjCompilationUnit extends org.eclipse.jdt.internal.compiler.batch.CompilationUnit {
        EcjCompilationUnit(char[] contents, String fileName) {
            super(contents, fileName, "UTF-8");
        }
    }
}
