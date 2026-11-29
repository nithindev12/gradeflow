package com.gradeflow.server;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * The API tests against a real PostgreSQL server (the database used in production),
 * started in-process for the test run.
 */
@SpringBootTest(properties = {
        "gradeflow.auth-mode=clerk",
        "gradeflow.clerk-publishable-key=" + TestKeys.PUBLISHABLE_KEY
})
class PostgresApiTest extends ApiIntegrationTest {

    private static EmbeddedPostgres postgres;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        try {
            if (postgres == null) {
                postgres = EmbeddedPostgres.start();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        registry.add("gradeflow.database-url",
                () -> "postgresql://postgres:postgres@localhost:" + postgres.getPort() + "/postgres");
    }

    @AfterAll
    static void stop() throws IOException {
        if (postgres != null) {
            postgres.close();
            postgres = null;
        }
    }
}
