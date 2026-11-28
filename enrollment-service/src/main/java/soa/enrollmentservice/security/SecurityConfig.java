package soa.enrollmentservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**", "/error").permitAll()
                        // Cart endpoints restricted to STUDENT
                        .requestMatchers("/cart/**").hasRole("STUDENT")
                        // Waitlist endpoints
                        .requestMatchers(HttpMethod.GET, "/waitlist/*/position").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/waitlist/*").hasRole("ADMIN")
                        // Certificate download — student's own or ADMIN
                        .requestMatchers(HttpMethod.GET, "/enrollments/*/certificate").authenticated()
                        // Admin reporting endpoint
                        .requestMatchers(HttpMethod.GET, "/enrollments/admin/report").hasRole("ADMIN")
                        // Inter-service check
                        .requestMatchers(HttpMethod.GET, "/enrollments/*/exists", "/enrollments/check-access").authenticated()
                        // Enrollment creation restricted to STUDENT and ADMIN
                        .requestMatchers(HttpMethod.POST, "/enrollments").hasAnyRole("STUDENT", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/enrollments/by-student/**").hasAnyRole("STUDENT", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/enrollments/*/cancel").hasAnyRole("STUDENT", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/enrollments/*/reconcile").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/enrollments/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/enrollments/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Authorization Required\"}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"error\":\"FORBIDDEN\",\"message\":\"Access denied for this role\"}");
                        })
                );

        return http.build();
    }

    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(JwtAuthenticationFilter filter) {
        org.springframework.boot.web.servlet.FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}