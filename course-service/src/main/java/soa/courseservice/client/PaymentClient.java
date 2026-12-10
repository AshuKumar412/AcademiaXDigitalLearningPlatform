package soa.courseservice.client;

import java.util.List;
import java.util.Map;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "payment-service", url = "${payment.service.url:}")
public interface PaymentClient {

    @GetMapping("/purchases/internal/revenue-by-courses")
    Map<String, Object> getRevenueByCourses(@RequestParam("courseIds") List<Long> courseIds);
}
