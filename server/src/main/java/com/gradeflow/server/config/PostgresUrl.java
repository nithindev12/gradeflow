package com.gradeflow.server.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts the connection string that Neon, Supabase, Render etc. show
 * ({@code postgresql://user:password@host/database?sslmode=require}) into the
 * JDBC URL, user name and password that Java needs. A value that already starts
 * with {@code jdbc:} is used unchanged.
 */
public record PostgresUrl(String jdbcUrl, String username, String password) {

    public static PostgresUrl parse(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.startsWith("jdbc:")) {
            return new PostgresUrl(value, null, null);
        }
        if (!value.startsWith("postgres://") && !value.startsWith("postgresql://")) {
            throw new IllegalArgumentException(
                    "DATABASE_URL must start with postgresql:// (copy the connection string from your database provider)");
        }
        URI uri = URI.create(value.replaceFirst("^postgres(ql)?://", "http://"));
        String username = null;
        String password = null;
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null) {
            int colon = userInfo.indexOf(':');
            username = decode(colon >= 0 ? userInfo.substring(0, colon) : userInfo);
            password = colon >= 0 ? decode(userInfo.substring(colon + 1)) : null;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("DATABASE_URL has no host name");
        }
        int port = uri.getPort() > 0 ? uri.getPort() : 5432;
        String database = uri.getRawPath() == null || uri.getRawPath().length() <= 1
                ? "postgres" : uri.getRawPath().substring(1);

        List<String> params = new ArrayList<>();
        boolean hasSslMode = false;
        if (uri.getRawQuery() != null) {
            for (String param : uri.getRawQuery().split("&")) {
                if (param.isBlank() || param.startsWith("channel_binding=")) {
                    continue; // libpq-only option that the Java driver does not understand
                }
                hasSslMode |= param.startsWith("sslmode=");
                params.add(param);
            }
        }
        if (!hasSslMode && !isLocal(host)) {
            params.add("sslmode=require");
        }
        String jdbc = "jdbc:postgresql://" + host + ":" + port + "/" + database
                + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return new PostgresUrl(jdbc, username, password);
    }

    /** The JDBC URL without credentials, safe to log. */
    public String describe() {
        int query = jdbcUrl.indexOf('?');
        return query >= 0 ? jdbcUrl.substring(0, query) : jdbcUrl;
    }

    private static boolean isLocal(String host) {
        return host.equals("localhost") || host.equals("127.0.0.1");
    }

    private static String decode(String part) {
        return URLDecoder.decode(part, StandardCharsets.UTF_8);
    }
}
