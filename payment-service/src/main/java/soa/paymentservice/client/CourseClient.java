package soa.paymentservice.client;

import java.util.Map;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import soa.paymentservice.config.FeignClientConfig;

@FeignClient(name = "COURSE-SERVICE", url = "${course.service.url:}", configuration = FeignClientConfig.class)
public interface CourseClient {

    @GetMapping("/courses/{id}")
    Map<String, Object> getCourseById(@PathVariable("id") Long id);
}
