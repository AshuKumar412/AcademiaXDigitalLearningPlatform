package soa.enrollmentservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import soa.enrollmentservice.dto.WaitlistResponse;
import soa.enrollmentservice.service.WaitlistService;

import java.util.List;

@RestController
@RequestMapping("/waitlist")
public class WaitlistController {

    private final WaitlistService waitlistService;

    public WaitlistController(WaitlistService waitlistService) {
        this.waitlistService = waitlistService;
    }

    /**
     * GET /waitlist/{courseId}/position — student checks their own waitlist position
     */
    @GetMapping("/{courseId}/position")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<WaitlistResponse> getMyPosition(@PathVariable Long courseId) {
        return ResponseEntity.ok(waitlistService.getMyWaitlistPosition(courseId));
    }

    /**
     * GET /waitlist/{courseId} — admin views full waitlist for a course
     */
    @GetMapping("/{courseId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<WaitlistResponse>> getCourseWaitlist(@PathVariable Long courseId) {
        return ResponseEntity.ok(waitlistService.getCourseWaitlist(courseId));
    }
}
