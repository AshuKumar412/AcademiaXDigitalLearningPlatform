package soa.userservice;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import soa.userservice.config.RenderDatabaseUrlEnvironmentPostProcessor;

class DatabaseUrlNormalizationTest {

    @Test
    void convertsRenderInternalPostgresUrlToJdbc() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DB_URL", "postgresql://admin:secretPass@dpg-host-a/academiax_db");

        new RenderDatabaseUrlEnvironmentPostProcessor()
                .postProcessEnvironment(env, new SpringApplication());

        assertEquals("jdbc:postgresql://dpg-host-a:5432/academiax_db", env.getProperty("spring.datasource.url"));
        assertEquals("admin", env.getProperty("spring.datasource.username"));
        assertEquals("secretPass", env.getProperty("spring.datasource.password"));
    }

    @Test
    void preservesExplicitDbCredentialsAndQueryParams() {
        Map<String, Object> props = RenderDatabaseUrlEnvironmentPostProcessor.parseToJdbcProperties(
                "postgres://ignoredUser:ignoredPass@dpg-host.oregon-postgres.render.com/academiax_db?sslmode=require",
                "explicitUser",
                "explicitPass");

        assertEquals("jdbc:postgresql://dpg-host.oregon-postgres.render.com:5432/academiax_db?sslmode=require",
                props.get("spring.datasource.url"));
        assertNull(props.get("spring.datasource.username"));
        assertNull(props.get("spring.datasource.password"));
    }

    @Test
    void leavesStandardJdbcUrlUntouched() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DB_URL", "jdbc:postgresql://localhost:5432/academiax_db")
                .withProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/academiax_db");

        new RenderDatabaseUrlEnvironmentPostProcessor()
                .postProcessEnvironment(env, new SpringApplication());

        assertEquals("jdbc:postgresql://localhost:5432/academiax_db", env.getProperty("spring.datasource.url"));
    }
}
