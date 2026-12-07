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
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class CampuSphereApplication {

    private static final Logger log = LoggerFactory.getLogger(CampuSphereApplication.class);

    public static void main(String[] args) {
        String tz = trimToNull(System.getenv("APP_TIMEZONE"));
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(tz != null ? tz : "Asia/Kolkata")));
        configureRailwayDefaults();
        SpringApplication app = new SpringApplication(CampuSphereApplication.class);
        app.addListeners(new RailwayEnvironmentListener());
        app.run(args);
    }

    private static void configureRailwayDefaults() {
        String railwayEnv = trimToNull(System.getenv("RAILWAY_ENVIRONMENT"));
        if (railwayEnv == null) {
            return;
        }

        String publicDomain = trimToNull(System.getenv("RAILWAY_PUBLIC_DOMAIN"));
        if (trimToNull(System.getenv("APP_BASE_URL")) == null && publicDomain != null) {
            System.setProperty("APP_BASE_URL", "https://" + publicDomain);
        }

        String dbHost = validRemoteHost(System.getenv("DB_HOST"));
        String mysqlHost = validRemoteHost(System.getenv("MYSQLHOST"));
        String mysqlUrl = validMysqlUrl(firstNonBlank(
                System.getenv("MYSQL_URL"),
                System.getenv("MYSQL_PUBLIC_URL"),
                System.getenv("DATABASE_URL")
        ));

        boolean hasRemoteMysql = dbHost != null || mysqlHost != null || mysqlUrl != null;
        String requestedProfile = trimToNull(System.getenv("SPRING_PROFILES_ACTIVE"));

        if (!hasRemoteMysql) {
            log.warn("Railway detected (env={}) with no valid MySQL host/URL configured "
                    + "(DB_HOST={}, MYSQLHOST={}, MYSQL_URL={}). Falling back to 'local' embedded H2 profile so the app starts cleanly.",
                    railwayEnv,
                    maskPresence(System.getenv("DB_HOST")),
                    maskPresence(System.getenv("MYSQLHOST")),
                    maskPresence(firstNonBlank(System.getenv("MYSQL_URL"), System.getenv("MYSQL_PUBLIC_URL"), System.getenv("DATABASE_URL"))));
            System.setProperty("spring.profiles.active", "local");
        } else if (requestedProfile == null || "dev".equalsIgnoreCase(requestedProfile)) {
            System.setProperty("spring.profiles.active", "prod");
        }
    }

    private static String validRemoteHost(String host) {
        String h = trimToNull(host);
        if (h == null || "localhost".equalsIgnoreCase(h) || "127.0.0.1".equals(h) || h.contains("${{")) {
            return null;
        }
        return h;
    }

    private static String validMysqlUrl(String url) {
        String u = trimToNull(url);
        if (u == null || u.contains("${{") || !u.toLowerCase(Locale.ROOT).startsWith("mysql://")) {
            return null;
        }
        return u;
    }

    private static String maskPresence(String value) {
        String v = trimToNull(value);
        if (v == null) {
            return "unset";
        }
        if (v.contains("${{")) {
            return "unresolved-ref";
        }
        if ("localhost".equalsIgnoreCase(v) || "127.0.0.1".equals(v)) {
            return "localhost";
        }
        return "set";
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            String trimmed = trimToNull(v);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Normalizes cloud MySQL connection URLs (e.g., Railway MYSQL_URL or Aiven service URIs)
     * into datasource properties and logs the resolved datasource target (without credentials).
     */
    static class RailwayEnvironmentListener implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

        private static final String[] MYSQL_ENV_KEYS = {
            "DB_HOST", "DB_PORT", "DB_NAME", "DB_USERNAME", "DB_PASSWORD",
            "MYSQLHOST", "MYSQLPORT", "MYSQLDATABASE", "MYSQLUSER", "MYSQLPASSWORD"
        };

        @Override
        public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
            ConfigurableEnvironment env = event.getEnvironment();
            Map<String, Object> overrides = new HashMap<>();

            // Neutralize any unresolved Railway ${{...}} placeholders so Spring doesn't throw PlaceholderResolutionException.
            for (String key : MYSQL_ENV_KEYS) {
                String raw = System.getenv(key);
                if (raw != null && raw.contains("${{")) {
                    overrides.put(key, "");
                }
            }

            String dbHost = trimToNull(System.getenv("DB_HOST"));
            String mysqlHost = validRemoteHost(System.getenv("MYSQLHOST"));
            String mysqlUrl = validMysqlUrl(firstNonBlank(
                    System.getenv("MYSQL_URL"),
                    System.getenv("MYSQL_PUBLIC_URL"),
                    System.getenv("DATABASE_URL")
            ));
            boolean onRailway = trimToNull(System.getenv("RAILWAY_ENVIRONMENT")) != null;

            if (onRailway && (dbHost == null || "localhost".equalsIgnoreCase(dbHost) || dbHost.contains("${{"))
                    && mysqlHost != null) {
                overrides.put("DB_HOST", mysqlHost);
                dbHost = mysqlHost;
            }

            if ((validRemoteHost(dbHost) == null) && mysqlUrl != null) {
                parseMysqlUrl(mysqlUrl, overrides);
            }

            if (!overrides.isEmpty()) {
                env.getPropertySources().addFirst(new MapPropertySource("cloudMysqlOverrides", overrides));
            }

            String jdbcUrl = env.getProperty("spring.datasource.url", "");
            String profiles = String.join(",", env.getActiveProfiles());
            log.info("Startup datasource target [profiles={}, railway={}]: {}",
                    profiles.isEmpty() ? "default" : profiles, onRailway, jdbcUrl);
        }

        private void parseMysqlUrl(String rawUrl, Map<String, Object> overrides) {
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
                if (trimToNull(System.getenv("DB_USE_SSL")) == null && query != null) {
                    String qLower = query.toLowerCase(Locale.ROOT);
                    if (qLower.contains("ssl-mode=required") || qLower.contains("ssl=true") || qLower.contains("usessl=true")) {
                        overrides.put("DB_USE_SSL", "true");
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not parse MYSQL_URL / DATABASE_URL: {}", ex.getMessage());
            }
        }
    }
}
