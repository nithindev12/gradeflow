package com.gradeflow.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/**
 * Server settings, normally supplied as environment variables (see
 * {@code application.properties} for the variable names).
 *
 * @param authMode             {@code clerk} (default) or {@code dev} (local testing only, no sign-in)
 * @param clerkPublishableKey  the Clerk publishable key; the token issuer is derived from it
 * @param clerkIssuer          optional explicit issuer (Clerk "Frontend API URL"); overrides the derived one
 * @param allowedOrigins       web addresses allowed to call the API (the React app's URL)
 * @param databaseUrl          PostgreSQL connection string, e.g. from Neon; blank = local embedded database
 * @param localJdbcUrl         JDBC URL of the embedded database used when {@code databaseUrl} is blank
 * @param timeZone             time zone for "today" (marksheet issue dates, date-of-birth checks)
 */
@ConfigurationProperties("gradeflow")
public record GradeflowProperties(String authMode, String clerkPublishableKey, String clerkIssuer,
                                  List<String> allowedOrigins, String databaseUrl, String localJdbcUrl,
                                  String timeZone) {

    public boolean isDevAuth() {
        return authMode != null && authMode.trim().toLowerCase(Locale.ROOT).equals("dev");
    }

    public boolean usesExternalDatabase() {
        return databaseUrl != null && !databaseUrl.isBlank();
    }

    public List<String> normalizedOrigins() {
        if (allowedOrigins == null) {
            return List.of();
        }
        return allowedOrigins.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.endsWith("/") ? s.substring(0, s.length() - 1) : s)
                .toList();
    }

    public ZoneId zone() {
        return timeZone == null || timeZone.isBlank() ? ZoneId.of("Asia/Kolkata") : ZoneId.of(timeZone.trim());
    }
}
