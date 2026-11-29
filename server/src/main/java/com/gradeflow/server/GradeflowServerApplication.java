package com.gradeflow.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the GradeFlow web server.
 *
 * <p>The server exposes the desktop app's use cases (students, settings,
 * results, statistics, marksheets) as a JSON API for the React web app. Each
 * signed-in teacher gets a separate workspace in the database.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class GradeflowServerApplication {

    public static void main(String[] args) {
        // The shared export code uses java.awt types; no window is ever opened on the server.
        System.setProperty("java.awt.headless", "true");
        SpringApplication.run(GradeflowServerApplication.class, args);
    }
}
