package com.ltm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * @SpringBootApplication = @Configuration + @ComponentScan("com.ltm") + @EnableAutoConfiguration.
 * Auto-configuration creates the DataSource (HikariCP), JdbcTemplate and transaction manager
 * from application-{profile}.properties, so no hand-written config class is needed.
 */
@SpringBootApplication
public class TransferServiceApplication {

    public static void main(String[] args) {
        // Init phase: container starts, beans created & wired.
        // Use phase: web requests on http://localhost:8080
        // Cleanup phase: context is closed when the app shuts down.
        SpringApplication.run(TransferServiceApplication.class, args);
    }
}
