package com.campussphere;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@SpringBootApplication
@EnableScheduling
public class CampuSphereApplication {

    private static final Logger log = LoggerFactory.getLogger(CampuSphereApplication.class);

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(CampuSphereApplication.class);
        app.addListeners(new RailwayEnvironmentListener());
        app.run(args);
    }

    /**
     * Normalizes cloud MySQL connection URLs (e.g., Railway MYSQL_URL or Aiven service URIs)
     * into datasource properties and logs the resolved datasource target (without credentials).
     */
    static class RailwayEnvironmentListener implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

        @Override
        public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
            ConfigurableEnvironment env = event.getEnvironment();
            Map<String, Object> overrides = new HashMap<>();

            String dbHost = trimToNull(env.getProperty("DB_HOST"));
            String mysqlHost = trimToNull(env.getProperty("MYSQLHOST"));
            String mysqlUrl = firstNonBlank(
                    env.getProperty("MYSQL_URL"),
                    env.getProperty("MYSQL_PUBLIC_URL"),
                    env.getProperty("DATABASE_URL")
            );
            boolean onRailway = trimToNull(env.getProperty("RAILWAY_ENVIRONMENT")) != null;

            // If someone copied DB_HOST=localhost from .env.example onto Railway alongside MYSQLHOST, prefer MYSQLHOST.
            if (onRailway && "localhost".equalsIgnoreCase(dbHost) && mysqlHost != null && !"localhost".equalsIgnoreCase(mysqlHost)) {
                overrides.put("DB_HOST", mysqlHost);
                dbHost = mysqlHost;
            }

            if ((dbHost == null || (onRailway && "localhost".equalsIgnoreCase(dbHost)))
                    && mysqlUrl != null && mysqlUrl.toLowerCase(Locale.ROOT).startsWith("mysql://")) {
                parseMysqlUrl(mysqlUrl, overrides, env);
            }

            if (!overrides.isEmpty()) {
                env.getPropertySources().addFirst(new MapPropertySource("cloudMysqlOverrides", overrides));
            }

            String jdbcUrl = env.getProperty("spring.datasource.url", "");
            String profiles = String.join(",", env.getActiveProfiles());
            log.info("Startup datasource target [profiles={}, railway={}]: {}",
                    profiles.isEmpty() ? "default" : profiles, onRailway, jdbcUrl);
        }

        private void parseMysqlUrl(String rawUrl, Map<String, Object> overrides, ConfigurableEnvironment env) {
            try {
                URI uri = URI.create(rawUrl.trim());
                if (uri.getHost() != null) {
                    overrides.put("DB_HOST", uri.getHost());
                }
                if (uri.getPort() > 0) {
                    overrides.put("DB_PORT", String.valueOf(uri.getPort()));
                }
                if (uri.getPath() != null && uri.getPath().length() > 1) {
                    overrides.put("DB_NAME", uri.getPath().substring(1));
                }
                if (uri.getRawUserInfo() != null) {
                    String[] parts = uri.getRawUserInfo().split(":", 2);
                    overrides.put("DB_USERNAME", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
                    if (parts.length > 1) {
                        overrides.put("DB_PASSWORD", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                    }
                }
                String query = uri.getQuery();
                if (trimToNull(env.getProperty("DB_USE_SSL")) == null && query != null) {
                    String qLower = query.toLowerCase(Locale.ROOT);
                    if (qLower.contains("ssl-mode=required") || qLower.contains("ssl=true") || qLower.contains("usessl=true")) {
                        overrides.put("DB_USE_SSL", "true");
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not parse MYSQL_URL / DATABASE_URL: {}", ex.getMessage());
            }
        }

        private String firstNonBlank(String... values) {
            for (String v : values) {
                String trimmed = trimToNull(v);
                if (trimmed != null) {
                    return trimmed;
                }
            }
            return null;
        }

        private String trimToNull(String value) {
            if (value == null) {
                return null;
            }
            String trimmed = value.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
    }
}
