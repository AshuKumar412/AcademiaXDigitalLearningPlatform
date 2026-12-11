package soa.enrollmentservice.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Normalizes Render's postgresql:// or postgres:// connection URLs into a valid
 * PostgreSQL JDBC URL (jdbc:postgresql://host:port/database) before DataSource initialization.
 */
public class RenderDatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String rawUrl = firstNonBlank(
                environment.getProperty("DB_URL"),
                environment.getProperty("DATABASE_URL"),
                environment.getProperty("spring.datasource.url")
        );
        if (rawUrl == null) {
            return;
        }

        String trimmed = rawUrl.trim();
        if (!trimmed.startsWith("postgresql://") && !trimmed.startsWith("postgres://")) {
            return;
        }

        Map<String, Object> overrides = parseToJdbcProperties(
                trimmed,
                environment.getProperty("DB_USERNAME"),
                environment.getProperty("DB_PASSWORD")
        );
        if (!overrides.isEmpty()) {
            environment.getPropertySources().addFirst(
                    new MapPropertySource("renderDatabaseUrlNormalization", overrides));
        }
    }

    public static Map<String, Object> parseToJdbcProperties(
            String rawUrl, String existingUsername, String existingPassword) {
        Map<String, Object> props = new HashMap<>();
        String normalizedScheme = rawUrl.startsWith("postgres://")
                ? "postgresql://" + rawUrl.substring("postgres://".length())
                : rawUrl;

        URI uri = URI.create(normalizedScheme);
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return props;
        }

        int port = uri.getPort() > 0 ? uri.getPort() : 5432;
        String path = (uri.getPath() != null && !uri.getPath().isBlank()) ? uri.getPath() : "/academiax_db";
        String query = uri.getRawQuery();

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://")
                .append(host)
                .append(":")
                .append(port)
                .append(path);
        if (query != null && !query.isBlank()) {
            jdbcUrl.append("?").append(query);
        }
        props.put("spring.datasource.url", jdbcUrl.toString());

        String userInfo = uri.getRawUserInfo();
        if (userInfo != null && !userInfo.isBlank()) {
            String[] parts = userInfo.split(":", 2);
            if ((existingUsername == null || existingUsername.isBlank()) && parts.length >= 1 && !parts[0].isBlank()) {
                props.put("spring.datasource.username", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
            }
            if ((existingPassword == null || existingPassword.isBlank()) && parts.length == 2 && !parts[1].isBlank()) {
                props.put("spring.datasource.password", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        return props;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}
