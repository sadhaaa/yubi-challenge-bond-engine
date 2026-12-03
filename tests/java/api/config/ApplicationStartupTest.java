package api.config;

import api.BondEngineApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Verifies that the Spring Boot application context starts successfully. */
@SpringBootTest(classes = BondEngineApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ApplicationStartupTest {

    /** Starts the application context without requiring an HTTP server. */
    @Test
    void applicationContextStarts() {
    }
}
