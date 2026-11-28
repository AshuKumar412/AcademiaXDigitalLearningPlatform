package soa.enrollmentservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import soa.enrollmentservice.dto.WaitlistResponse;
import soa.enrollmentservice.model.WaitlistEntry;
import soa.enrollmentservice.repository.WaitlistRepository;

import java.util.List;
import java.util.Optional;

@Service
public class WaitlistService {

    private static final Logger log = LoggerFactory.getLogger(WaitlistService.class);

    private final WaitlistRepository waitlistRepository;

    public WaitlistService(WaitlistRepository waitlistRepository) {
        this.waitlistRepository = waitlistRepository;
    }

    /**
     * Add a student to the waitlist for a course.
     * Returns the waitlist position (1-based).
     */
    @Transactional
    public WaitlistResponse addToWaitlist(Long courseId, String studentId) {
        // Idempotent — if already waiting, return existing entry
        Optional<WaitlistEntry> existing = waitlistRepository.findByCourseIdAndStudentIdAndStatus(courseId, studentId, "WAITING");
        if (existing.isPresent()) {
            return convertToResponse(existing.get());
        }

        // Calculate next position
        Integer maxPos = waitlistRepository.findMaxPositionByCourseId(courseId);
        int nextPos = (maxPos == null ? 0 : maxPos) + 1;

        WaitlistEntry entry = new WaitlistEntry();
        entry.setCourseId(courseId);
        entry.setStudentId(studentId);
        entry.setPosition(nextPos);
        entry.setStatus("WAITING");

        WaitlistEntry saved = waitlistRepository.save(entry);
        log.info("Student {} added to waitlist for course {} at position {}", studentId, courseId, nextPos);
        return convertToResponse(saved);
    }

    /**
     * Get the waitlist position of the current authenticated student for a course.
     */
    public WaitlistResponse getMyWaitlistPosition(Long courseId) {
        String studentId = resolveCurrentUser();
        Optional<WaitlistEntry> entry = waitlistRepository.findByCourseIdAndStudentIdAndStatus(courseId, studentId, "WAITING");
        if (entry.isEmpty()) {
            WaitlistResponse notOnList = new WaitlistResponse();
            notOnList.setCourseId(courseId);
            notOnList.setStudentId(studentId);
            notOnList.setPosition(-1);
            notOnList.setStatus("NOT_WAITLISTED");
            return notOnList;
        }
        return convertToResponse(entry.get());
    }

    /**
     * Promote the next waitlisted student when a seat becomes available.
     * Returns the promoted entry, or null if waitlist is empty.
     */
    @Transactional
    public WaitlistEntry promoteNextInWaitlist(Long courseId) {
        List<WaitlistEntry> waiting = waitlistRepository.findByCourseIdAndStatusOrderByPositionAsc(courseId, "WAITING");
        if (waiting.isEmpty()) {
            return null;
        }
        WaitlistEntry next = waiting.get(0);
        next.setStatus("PROMOTED");
        WaitlistEntry promoted = waitlistRepository.save(next);
        log.info("Promoted student {} from waitlist for course {} (was position {})",
                next.getStudentId(), courseId, next.getPosition());
        return promoted;
    }

    /**
     * Cancel a student's waitlist entry for a course.
     */
    @Transactional
    public void cancelWaitlistEntry(Long courseId, String studentId) {
        waitlistRepository.findByCourseIdAndStudentIdAndStatus(courseId, studentId, "WAITING")
                .ifPresent(entry -> {
                    entry.setStatus("CANCELLED");
                    waitlistRepository.save(entry);
                    log.info("Cancelled waitlist entry for student {} on course {}", studentId, courseId);
                });
    }

    /**
     * Get full waitlist for a course (admin only).
     */
    public List<WaitlistResponse> getCourseWaitlist(Long courseId) {
        return waitlistRepository.findByCourseIdAndStatusOrderByPositionAsc(courseId, "WAITING")
                .stream().map(this::convertToResponse).toList();
    }

    private String resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new AccessDeniedException("Authentication required");
        }
        return auth.getName();
    }

    public WaitlistResponse convertToResponse(WaitlistEntry entry) {
        WaitlistResponse resp = new WaitlistResponse();
        resp.setId(entry.getId());
        resp.setCourseId(entry.getCourseId());
        resp.setStudentId(entry.getStudentId());
        resp.setPosition(entry.getPosition());
        resp.setStatus(entry.getStatus());
        resp.setCreatedAt(entry.getCreatedAt());
        resp.setPromotedEnrollmentId(entry.getPromotedEnrollmentId());
        return resp;
    }
}
