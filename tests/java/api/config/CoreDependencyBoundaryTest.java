package api.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;

/** Protects the dependency boundary between the standalone core and the Spring API. */
class CoreDependencyBoundaryTest {
    private static final Pattern SPRING_IMPORT = Pattern.compile(
            "(?m)^\\s*import\\s+(?:static\\s+)?org\\.springframework(?:\\.|;)" );

    /** Fails if any Java source in core imports a Spring Framework type. */
    @Test
    void coreSourcesDoNotImportSpring() throws IOException {
        Path coreSource = Path.of("src", "main", "java", "core");

        try (var paths = Files.walk(coreSource)) {
            for (Path sourceFile : paths.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(sourceFile);

                assertFalse(SPRING_IMPORT.matcher(source).find(),
                        () -> sourceFile + " must not import org.springframework");
            }
        }
    }
}
