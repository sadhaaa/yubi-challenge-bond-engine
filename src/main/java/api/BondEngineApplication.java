package api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Starts the Spring Boot API application while keeping the core library independent of Spring. */
@SpringBootApplication
public class BondEngineApplication {

    /** Launches the embedded application context. */
    public static void main(String[] args) {
        SpringApplication.run(BondEngineApplication.class, args);
    }
}
