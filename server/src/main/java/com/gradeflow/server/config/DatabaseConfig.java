package com.gradeflow.server.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.time.Clock;

/**
 * Connects to PostgreSQL when {@code DATABASE_URL} is set (production), or to an
 * embedded H2 database file otherwise (local development and tests).
 */
@Configuration
public class DatabaseConfig {

    private static final Logger LOG = LoggerFactory.getLogger(DatabaseConfig.class);

    @Bean
    public DataSource dataSource(GradeflowProperties properties) {
        HikariConfig config = new HikariConfig();
        if (properties.usesExternalDatabase()) {
            PostgresUrl url = PostgresUrl.parse(properties.databaseUrl());
            config.setJdbcUrl(url.jdbcUrl());
            if (url.username() != null) {
                config.setUsername(url.username());
            }
            if (url.password() != null) {
                config.setPassword(url.password());
            }
            LOG.info("Using PostgreSQL database at {}", url.describe());
        } else {
            config.setJdbcUrl(properties.localJdbcUrl());
            config.setUsername("sa");
            config.setPassword("");
            LOG.info("DATABASE_URL is not set: using the local embedded database ({})", properties.localJdbcUrl());
        }
        // Free hosted databases (e.g. Neon) suspend when idle and drop connections, so keep the pool small
        // and recycle connections regularly.
        config.setMaximumPoolSize(5);
        config.setMinimumIdle(0);
        config.setIdleTimeout(60_000);
        config.setMaxLifetime(300_000);
        config.setConnectionTimeout(30_000);
        config.setPoolName("gradeflow");
        return new HikariDataSource(config);
    }

    @Bean
    public Clock clock(GradeflowProperties properties) {
        return Clock.system(properties.zone());
    }
}
