package soa.paymentservice.client;

import java.util.Map;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import soa.paymentservice.config.FeignClientConfig;

@FeignClient(name = "USER-SERVICE", url = "${user.service.url:}", configuration = FeignClientConfig.class)
public interface UserClient {

    @GetMapping("/users/{userId}")
    Map<String, Object> getUserById(@PathVariable("userId") String userId);
}
