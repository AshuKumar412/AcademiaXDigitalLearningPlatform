package soa.courseservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "enrollment-service", url = "${enrollment.service.url:}")
public interface EnrollmentClient {

    @GetMapping("/enrollments/check-access")
    Boolean hasEnrolledAccess(
            @RequestParam("courseId") Long courseId,
            @RequestParam("studentId") String studentId);
}
