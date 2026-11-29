package com.gradeflow.server.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigParsingTest {

    @Test
    void neonConnectionStringBecomesJdbcUrlWithCredentials() {
        PostgresUrl url = PostgresUrl.parse(
                "postgresql://neondb_owner:p%40ss@ep-cool-1.ap-southeast-1.aws.neon.tech/neondb"
                        + "?sslmode=require&channel_binding=require");
        assertThat(url.jdbcUrl())
                .isEqualTo("jdbc:postgresql://ep-cool-1.ap-southeast-1.aws.neon.tech:5432/neondb?sslmode=require");
        assertThat(url.username()).isEqualTo("neondb_owner");
        assertThat(url.password()).isEqualTo("p@ss");
        assertThat(url.describe()).doesNotContain("p@ss");
    }

    @Test
    void sslIsRequiredForRemoteHostsAndJdbcUrlsAreKept() {
        assertThat(PostgresUrl.parse("postgres://u:p@db.example.com:6543/app").jdbcUrl())
                .isEqualTo("jdbc:postgresql://db.example.com:6543/app?sslmode=require");
        assertThat(PostgresUrl.parse("postgresql://u:p@localhost/app").jdbcUrl())
                .isEqualTo("jdbc:postgresql://localhost:5432/app");
        assertThat(PostgresUrl.parse("jdbc:postgresql://h/db").jdbcUrl()).isEqualTo("jdbc:postgresql://h/db");
        assertThatThrownBy(() -> PostgresUrl.parse("mysql://x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void clerkIssuerIsDerivedFromThePublishableKey() {
        assertThat(ClerkKeys.issuerFromPublishableKey("pk_test_ZXhhbXBsZS1hcHAtMTIuY2xlcmsuYWNjb3VudHMuZGV2JA"))
                .isEqualTo("https://example-app-12.clerk.accounts.dev");
        assertThatThrownBy(() -> ClerkKeys.issuerFromPublishableKey("sk_test_abc"))
                .hasMessageContaining("secret key");
        assertThatThrownBy(() -> ClerkKeys.issuerFromPublishableKey(""))
                .hasMessageContaining("CLERK_PUBLISHABLE_KEY");
        assertThat(ClerkKeys.normalizeIssuer("example.clerk.accounts.dev/"))
                .isEqualTo("https://example.clerk.accounts.dev");
    }
}
