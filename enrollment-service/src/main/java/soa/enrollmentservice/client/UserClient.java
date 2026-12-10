package soa.enrollmentservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import soa.enrollmentservice.dto.UserClientResponse;

@FeignClient(name = "user-service", url = "${user.service.url:}")
public interface UserClient {

    @GetMapping("/users/{userId}/exists")
    ResponseEntity<Boolean> existsById(@PathVariable("userId") String userId);

    @GetMapping("/users/{userId}")
    ResponseEntity<UserClientResponse> getUserById(@PathVariable("userId") String userId);
}
