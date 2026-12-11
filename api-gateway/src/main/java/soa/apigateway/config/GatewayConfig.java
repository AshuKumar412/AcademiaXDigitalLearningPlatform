package soa.apigateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions;
import org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import java.net.URI;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.filter.LoadBalancerFilterFunctions.lb;

@Configuration
public class GatewayConfig {

    @Value("${auth.service.url:}")
    private String authServiceUrl;

    @Value("${user.service.url:}")
    private String userServiceUrl;

    @Value("${course.service.url:}")
    private String courseServiceUrl;

    @Value("${enrollment.service.url:}")
    private String enrollmentServiceUrl;

    @Value("${payment.service.url:}")
    private String paymentServiceUrl;

    private RouterFunction<ServerResponse> buildRoute(
            String id,
            java.util.function.Predicate<org.springframework.web.servlet.function.ServerRequest> predicate,
            String serviceId,
            String directUrl) {
        if (directUrl != null && !directUrl.isBlank()) {
            return GatewayRouterFunctions.route(id)
                    .route(predicate::test, HandlerFunctions.http())
                    .before(uri(URI.create(directUrl.trim())))
                    .build();
        }
        return GatewayRouterFunctions.route(id)
                .route(predicate::test, HandlerFunctions.http())
                .filter(lb(serviceId))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> gatewayRoutes() {

        return buildRoute("auth-service",
                        request -> request.path().startsWith("/auth"),
                        "AUTH-SERVICE", authServiceUrl)
                .and(buildRoute("user-service",
                        request -> request.path().startsWith("/users"),
                        "USER-SERVICE", userServiceUrl))
                .and(buildRoute("course-service",
                        request -> request.path().startsWith("/courses"),
                        "COURSE-SERVICE", courseServiceUrl))
                .and(buildRoute("enrollment-service",
                        request -> request.path().startsWith("/enrollments")
                                || request.path().startsWith("/notifications")
                                || request.path().startsWith("/cart")
                                || request.path().startsWith("/waitlist"),
                        "ENROLLMENT-SERVICE", enrollmentServiceUrl))
                .and(buildRoute("payment-service",
                        request -> request.path().startsWith("/payments")
                                || request.path().startsWith("/purchases"),
                        "PAYMENT-SERVICE", paymentServiceUrl))
                .and(buildRoute("auth-service-admin-settings",
                        request -> request.path().startsWith("/admin/settings"),
                        "AUTH-SERVICE", authServiceUrl));
    }
}