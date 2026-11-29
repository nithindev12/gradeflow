package com.gradeflow.server;

import org.springframework.boot.test.context.SpringBootTest;

/** The API tests against the embedded H2 database used for local development. */
@SpringBootTest(properties = {
        "gradeflow.auth-mode=clerk",
        "gradeflow.clerk-publishable-key=" + TestKeys.PUBLISHABLE_KEY,
        "gradeflow.database-url=",
        "gradeflow.local-jdbc-url=jdbc:h2:mem:gradeflow-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class H2ApiTest extends ApiIntegrationTest {
}
