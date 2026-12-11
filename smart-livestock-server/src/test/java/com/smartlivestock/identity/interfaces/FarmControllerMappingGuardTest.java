package com.smartlivestock.identity.interfaces;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Mapping-scan guard against new farm-scoped write endpoints landing without
 * the farm gate (#62 review "防漏" item). Strategy: SOURCE scan rather than
 * classpath reflection — reflection sees neither the mapping annotations on
 * handler methods reliably without a running Spring context nor the in-method
 * {@code requireFarmAdmin} calls, while the source of these two controllers is
 * stable and reviewable. Scope: the two identity controllers that own the
 * farm-management surface; broader ranch/iot farm-scoped endpoints are
 * covered by the FarmScopeInterceptor and tracked by separate issues.
 */
class FarmControllerMappingGuardTest {

    private static final Pattern WRITE_MAPPING = Pattern.compile(
            "@(Post|Put|Delete|Patch)Mapping");

    private List<Path> controllerSources() {
        Path base = Paths.get("src", "main", "java", "com", "smartlivestock", "identity", "interfaces");
        assertThat(base).as("controller source directory resolved from the Gradle working dir").exists();
        return List.of(base.resolve("FarmController.java"), base.resolve("OwnerWorkerController.java"));
    }

    @Test
    void everyFarmScopedWriteMethodIsGated() throws IOException {
        for (Path source : controllerSources()) {
            String code = stripComments(Files.readString(source));
            List<String> methods = handlerMethods(code);
            assertThat(methods)
                    .as("write handler methods found in %s", source.getFileName())
                    .isNotEmpty();

            for (String method : methods) {
                boolean gated = method.contains("@PreAuthorize")
                        || method.contains("requireFarmAdmin")
                        || method.contains("requireFarmMember");
                assertThat(gated)
                        .as("write method in %s must carry @PreAuthorize or call the farm gate: %s",
                                source.getFileName(), firstLine(method))
                        .isTrue();
            }
        }
    }

    /** Handler methods: from a write-mapping annotation to the closing brace at its own depth. */
    private List<String> handlerMethods(String code) {
        List<String> methods = new java.util.ArrayList<>();
        Matcher matcher = WRITE_MAPPING.matcher(code);
        while (matcher.find()) {
            // Only farm-scoped writes (path carries /farms/{farmId}); farm-less
            // mappings such as POST /farms are guarded by their own authority checks.
            String region = code.substring(matcher.start(), Math.min(matcher.end() + 200, code.length()));
            Matcher regionPath = Pattern.compile("\"([^\"]*)\"").matcher(region);
            String mappingPath = regionPath.find() ? regionPath.group(1) : "";
            if (!mappingPath.contains("/farms/{farmId}")) continue;

            // Skip the path template's own braces ({farmId}) — the method
            // body starts after the parameter list's closing paren.
            int closeParen = code.indexOf(')', matcher.end());
            int bodyStart = code.indexOf('{', closeParen);
            if (bodyStart < 0) continue;
            int depth = 0;
            int i = bodyStart;
            for (; i < code.length(); i++) {
                char c = code.charAt(i);
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) break;
                }
            }
            int annotationStart = code.lastIndexOf('@', matcher.start() - 1) < 0
                    ? code.lastIndexOf('\n', matcher.start())
                    : previousAnnotationStart(code, matcher.start());
            methods.add(code.substring(Math.max(0, annotationStart), i + 1));
        }
        return methods;
    }

    /** Include annotation lines directly above the mapping (e.g. @PreAuthorize sits above). */
    private int previousAnnotationStart(String code, int mappingStart) {
        int lineStart = code.lastIndexOf('\n', mappingStart) + 1;
        int probe = lineStart;
        for (int i = 0; i < 6; i++) {
            int prevLineEnd = probe > 0 ? code.lastIndexOf('\n', probe - 2) + 1 : 0;
            String prevLine = code.substring(prevLineEnd, probe).trim();
            if (prevLine.startsWith("@")) {
                probe = prevLineEnd;
            } else {
                break;
            }
        }
        return probe;
    }

    private String stripComments(String code) {
        return code
                .replaceAll("/\\*.*?\\*/", "")
                .replaceAll("//[^\n]*", "");
    }

    private String firstLine(String block) {
        return block.lines().findFirst().orElse("");
    }
}
