package com.gradeflow.server.config;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Helpers for Clerk configuration.
 *
 * <p>A Clerk publishable key looks like {@code pk_test_Y2xldmVyLWNhdC0xMi5jbGVyay5hY2NvdW50cy5kZXYk}.
 * The part after the second underscore is the base64-encoded "Frontend API"
 * host followed by {@code $}. That host is the issuer of every session token,
 * so the server only needs the (public) publishable key to verify sign-ins.</p>
 */
public final class ClerkKeys {

    private ClerkKeys() {
    }

    /** e.g. {@code https://clever-cat-12.clerk.accounts.dev} */
    public static String issuerFromPublishableKey(String publishableKey) {
        if (publishableKey == null || publishableKey.isBlank()) {
            throw new IllegalArgumentException("CLERK_PUBLISHABLE_KEY is not set");
        }
        String key = publishableKey.trim();
        if (!key.startsWith("pk_test_") && !key.startsWith("pk_live_")) {
            throw new IllegalArgumentException(
                    "CLERK_PUBLISHABLE_KEY should start with pk_test_ or pk_live_ (did you paste the secret key?)");
        }
        String encoded = key.substring("pk_test_".length());
        while (encoded.length() % 4 != 0) {
            encoded += "=";
        }
        String host;
        try {
            host = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("CLERK_PUBLISHABLE_KEY is not a valid Clerk publishable key", e);
        }
        if (host.endsWith("$")) {
            host = host.substring(0, host.length() - 1);
        }
        if (host.isBlank() || host.contains("/") || host.contains(" ")) {
            throw new IllegalArgumentException("CLERK_PUBLISHABLE_KEY is not a valid Clerk publishable key");
        }
        return "https://" + host;
    }

    public static String normalizeIssuer(String issuer) {
        String value = issuer.trim();
        if (!value.startsWith("http")) {
            value = "https://" + value;
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
