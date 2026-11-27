package com.aikg.service.git;

import com.aikg.model.node.KnowledgeNode;
import com.aikg.service.graph.GraphService;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Service
public class CodeParserService {
    private static final Logger log = LoggerFactory.getLogger(CodeParserService.class);

    private final GraphService graphService;

    // Supported file extensions for regex parsing
    private static final Set<String> SUPPORTED_EXTENSIONS = new HashSet<>(Arrays.asList(
        ".java", ".php", ".js", ".ts", ".jsx", ".tsx", ".py", ".cs", ".go", ".rb", ".kt", ".swift"
    ));

    // Regex patterns for classes and methods per extension
    private static final Map<String, Pattern> CLASS_PATTERNS = new HashMap<>();
    private static final Map<String, Pattern> METHOD_PATTERNS = new HashMap<>();

    static {
        // PHP
        CLASS_PATTERNS.put(".php", Pattern.compile("(?i)class\\s+([A-Za-z0-9_]+)"));
        METHOD_PATTERNS.put(".php", Pattern.compile("(?i)function\\s+([A-Za-z0-9_]+)"));

        // JS / TS
        Pattern jsClass = Pattern.compile("class\\s+([A-Za-z0-9_$]+)");
        Pattern jsMethod = Pattern.compile("(?:function\\s+([A-Za-z0-9_$]+))|(?:(?:const|let|var)\\s+([A-Za-z0-9_$]+)\\s*=\\s*(?:async\\s*)?(?:\\([^)]*\\)|[a-zA-Z_$][0-9a-zA-Z_$]*)\\s*=>)");
        CLASS_PATTERNS.put(".js", jsClass); METHOD_PATTERNS.put(".js", jsMethod);
        CLASS_PATTERNS.put(".ts", jsClass); METHOD_PATTERNS.put(".ts", jsMethod);
        CLASS_PATTERNS.put(".jsx", jsClass); METHOD_PATTERNS.put(".jsx", jsMethod);
        CLASS_PATTERNS.put(".tsx", jsClass); METHOD_PATTERNS.put(".tsx", jsMethod);

        // Python
        CLASS_PATTERNS.put(".py", Pattern.compile("class\\s+([A-Za-z0-9_]+)\\s*(?:\\([^)]*\\))?:"));
        METHOD_PATTERNS.put(".py", Pattern.compile("def\\s+([A-Za-z0-9_]+)\\s*\\("));

        // C#
        CLASS_PATTERNS.put(".cs", Pattern.compile("class\\s+([A-Za-z0-9_]+)"));
        METHOD_PATTERNS.put(".cs", Pattern.compile("(?:public|private|protected|internal)(?:\\s+(?:static|virtual|override|async|sealed))?\\s+[A-Za-z0-9_<>\\[\\]]+\\s+([A-Za-z0-9_]+)\\s*\\("));

        // Go
        CLASS_PATTERNS.put(".go", Pattern.compile("type\\s+([A-Za-z0-9_]+)\\s+(?:struct|interface)"));
        METHOD_PATTERNS.put(".go", Pattern.compile("func\\s+(?:\\([^)]+\\)\\s+)?([A-Za-z0-9_]+)\\s*\\("));

        // Ruby
        CLASS_PATTERNS.put(".rb", Pattern.compile("class\\s+([A-Za-z0-9_]+)"));
        METHOD_PATTERNS.put(".rb", Pattern.compile("def\\s+([A-Za-z0-9_]+)"));

        // Kotlin
        CLASS_PATTERNS.put(".kt", Pattern.compile("class\\s+([A-Za-z0-9_]+)"));
        METHOD_PATTERNS.put(".kt", Pattern.compile("fun\\s+([A-Za-z0-9_]+)"));

        // Swift
        CLASS_PATTERNS.put(".swift", Pattern.compile("(?:class|struct)\\s+([A-Za-z0-9_]+)"));
        METHOD_PATTERNS.put(".swift", Pattern.compile("func\\s+([A-Za-z0-9_]+)"));
    }

    public CodeParserService(GraphService graphService) {
        this.graphService = graphService;
    }

    /**
     * Scans the cloned repository for .java files and extracts classes and methods as KnowledgeNodes.
     */
    public void scanSourceCode(String projectId) {
        File repoDir = new File(System.getProperty("java.io.tmpdir"), "repos/" + projectId);
        if (!repoDir.exists()) {
            throw new RuntimeException("Repository directory does not exist. Please run Git sync first.");
        }

        try (Stream<Path> paths = Files.walk(repoDir.toPath())) {
            paths.filter(Files::isRegularFile)
                 .filter(p -> {
                     String name = p.toString();
                     int lastDot = name.lastIndexOf('.');
                     if (lastDot == -1) return false;
                     return SUPPORTED_EXTENSIONS.contains(name.substring(lastDot));
                 })
                 .forEach(p -> {
                     String name = p.toString();
                     if (name.endsWith(".java")) {
                         parseJavaFile(p.toFile(), projectId);
                     } else {
                         int lastDot = name.lastIndexOf('.');
                         String ext = name.substring(lastDot);
                         parseRegexFile(p.toFile(), projectId, ext);
                     }
                 });
        } catch (Exception e) {
            log.error("Failed to walk repository directory", e);
            throw new RuntimeException("Failed to scan source code", e);
        }
    }

    private void parseJavaFile(File file, String projectId) {
        try {
            CompilationUnit cu = StaticJavaParser.parse(file);
            
            // Create a node for the source file itself
            KnowledgeNode fileNode = new KnowledgeNode();
            String fileName = file.getName();
            fileNode.setBusinessId("FILE-" + fileName);
            fileNode.setType("SOURCE_FILE");
            fileNode.setName(fileName);
            fileNode.setProjectId(projectId);
            fileNode.addMetadata("path", file.getAbsolutePath());
            graphService.saveNode(fileNode);

            // Find all classes in the file
            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(c -> {
                String className = c.getNameAsString();
                KnowledgeNode classNode = new KnowledgeNode();
                classNode.setBusinessId("CLASS-" + className);
                classNode.setType("CLASS");
                classNode.setName(className);
                classNode.setProjectId(projectId);
                
                String packageName = cu.getPackageDeclaration().map(p -> p.getNameAsString()).orElse("");
                classNode.addMetadata("package", packageName);
                graphService.saveNode(classNode);

                // Link Class -> File
                graphService.createRelationship(
                    classNode.getBusinessId(), 
                    fileNode.getBusinessId(), 
                    "DEFINED_IN", 
                    "AST Parser", 
                    1.0, 
                    "FACT", 
                    projectId
                );

                // Find all methods in the class
                c.findAll(MethodDeclaration.class).forEach(m -> {
                    String methodName = m.getNameAsString();
                    KnowledgeNode methodNode = new KnowledgeNode();
                    methodNode.setBusinessId("METHOD-" + className + "." + methodName);
                    methodNode.setType("METHOD");
                    methodNode.setName(methodName);
                    methodNode.setProjectId(projectId);
                    methodNode.addMetadata("signature", m.getDeclarationAsString());
                    graphService.saveNode(methodNode);

                    // Link Method -> Class
                    graphService.createRelationship(
                        methodNode.getBusinessId(), 
                        classNode.getBusinessId(), 
                        "BELONGS_TO", 
                        "AST Parser", 
                        1.0, 
                        "FACT", 
                        projectId
                    );
                });
            });

        } catch (FileNotFoundException e) {
            log.warn("File not found for parsing: {}", file.getAbsolutePath());
        } catch (Exception e) {
            log.warn("Failed to parse java file: {}", file.getAbsolutePath(), e);
        }
    }

    private void parseRegexFile(File file, String projectId, String ext) {
        try {
            String content = Files.readString(file.toPath());
            
            KnowledgeNode fileNode = new KnowledgeNode();
            String fileName = file.getName();
            fileNode.setBusinessId("FILE-" + fileName);
            fileNode.setType("SOURCE_FILE");
            fileNode.setName(fileName);
            fileNode.setProjectId(projectId);
            fileNode.addMetadata("path", file.getAbsolutePath());
            graphService.saveNode(fileNode);

            Pattern classPattern = CLASS_PATTERNS.get(ext);
            Pattern methodPattern = METHOD_PATTERNS.get(ext);

            if (classPattern == null || methodPattern == null) return;

            // Simple heuristic: attach all methods to the last seen class in the file
            // If no class seen, attach to file.
            Matcher classMatcher = classPattern.matcher(content);
            Matcher methodMatcher = methodPattern.matcher(content);

            // To map methods to classes chronologically by position, we need all matches
            List<int[]> classPositions = new ArrayList<>();
            List<String> classNames = new ArrayList<>();
            
            while (classMatcher.find()) {
                classPositions.add(new int[]{classMatcher.start(), classMatcher.end()});
                classNames.add(classMatcher.group(1));
            }

            for (int i = 0; i < classNames.size(); i++) {
                String className = classNames.get(i);
                KnowledgeNode classNode = new KnowledgeNode();
                classNode.setBusinessId("CLASS-" + className);
                classNode.setType("CLASS");
                classNode.setName(className);
                classNode.setProjectId(projectId);
                graphService.saveNode(classNode);

                graphService.createRelationship(
                    classNode.getBusinessId(), 
                    fileNode.getBusinessId(), 
                    "DEFINED_IN", 
                    "Regex Parser", 
                    0.9, 
                    "AI_SUGGESTED", 
                    projectId
                );
            }

            while (methodMatcher.find()) {
                // Determine method name from groups (fallback for JS arrow functions)
                String methodName = null;
                for (int i = 1; i <= methodMatcher.groupCount(); i++) {
                    if (methodMatcher.group(i) != null) {
                        methodName = methodMatcher.group(i);
                        break;
                    }
                }
                if (methodName == null) continue;

                KnowledgeNode methodNode = new KnowledgeNode();
                
                // Find parent class based on position
                String parentClass = null;
                int methodStart = methodMatcher.start();
                for (int i = classPositions.size() - 1; i >= 0; i--) {
                    if (classPositions.get(i)[0] < methodStart) {
                        parentClass = classNames.get(i);
                        break;
                    }
                }

                String busId = parentClass != null ? parentClass + "." + methodName : methodName;
                methodNode.setBusinessId("METHOD-" + busId);
                methodNode.setType("METHOD");
                methodNode.setName(methodName);
                methodNode.setProjectId(projectId);
                graphService.saveNode(methodNode);

                if (parentClass != null) {
                    graphService.createRelationship(
                        methodNode.getBusinessId(), 
                        "CLASS-" + parentClass, 
                        "BELONGS_TO", 
                        "Regex Parser", 
                        0.9, 
                        "AI_SUGGESTED", 
                        projectId
                    );
                } else {
                    graphService.createRelationship(
                        methodNode.getBusinessId(), 
                        fileNode.getBusinessId(), 
                        "BELONGS_TO", 
                        "Regex Parser", 
                        0.9, 
                        "AI_SUGGESTED", 
                        projectId
                    );
                }
            }

        } catch (Exception e) {
            log.warn("Failed to regex parse file: {}", file.getAbsolutePath(), e);
        }
    }
}
