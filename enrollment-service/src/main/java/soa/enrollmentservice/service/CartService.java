package soa.enrollmentservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import soa.enrollmentservice.client.CourseClient;
import soa.enrollmentservice.dto.CartItemResponse;
import soa.enrollmentservice.dto.CartResponse;
import soa.enrollmentservice.dto.CourseClientResponse;
import soa.enrollmentservice.model.CartItem;
import soa.enrollmentservice.repository.CartItemRepository;
import soa.enrollmentservice.repository.EnrollmentRepository;

@Service
public class CartService {

    private static final List<String> ACTIVE_ENROLLMENT_STATUSES =
            List.of("ENROLLED", "COMPLETED", "PENDING_PAYMENT", "APPROVED");

    private final CartItemRepository cartItemRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseClient courseClient;

    @Value("${academiax.tax.rate:0.18}")
    private BigDecimal taxRate = new BigDecimal("0.18");

    public CartService(
            CartItemRepository cartItemRepository,
            EnrollmentRepository enrollmentRepository,
            CourseClient courseClient) {
        this.cartItemRepository = cartItemRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.courseClient = courseClient;
    }

    private String resolveAuthenticatedStudentId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new AccessDeniedException("Authentication is required to access cart");
        }
        return auth.getName();
    }

    @Transactional
    public CartResponse getCart() {
        String studentId = resolveAuthenticatedStudentId();
        return buildCartResponse(studentId, List.of());
    }

    @Transactional
    public CartResponse addItem(Long courseId) {
        if (courseId == null) {
            throw new IllegalArgumentException("courseId is required");
        }
        String studentId = resolveAuthenticatedStudentId();

        // Idempotent if already in cart
        if (cartItemRepository.findByStudentIdAndCourseId(studentId, courseId).isPresent()) {
            return buildCartResponse(studentId, List.of());
        }

        // Validate course and enrollment eligibility
        CourseClientResponse course = fetchCourse(courseId);
        if (course == null) {
            throw new IllegalArgumentException("Course not found: " + courseId);
        }
        // Block adding unpublished courses
        if (!"PUBLISHED".equalsIgnoreCase(course.getApprovalStatus())) {
            throw new IllegalStateException("Course is not available for purchase. Only published courses can be added to cart.");
        }
        if ("CLOSED".equalsIgnoreCase(course.getStatus())) {
            throw new IllegalStateException("Course enrollment is closed");
        }
        if (course.getAvailableSeats() <= 0) {
            throw new IllegalStateException("Course has no available seats");
        }
        if (enrollmentRepository.existsByStudentIdAndCourseIdAndStatusIn(
                studentId, courseId, ACTIVE_ENROLLMENT_STATUSES)) {
            throw new IllegalStateException("You are already enrolled or have a pending payment for this course");
        }

        CartItem item = new CartItem();
        item.setStudentId(studentId);
        item.setCourseId(courseId);
        item.setAddedAt(LocalDateTime.now());
        cartItemRepository.save(item);

        return buildCartResponse(studentId, List.of());
    }

    @Transactional
    public CartResponse removeItem(Long courseId) {
        String studentId = resolveAuthenticatedStudentId();
        cartItemRepository.deleteByStudentIdAndCourseId(studentId, courseId);
        return buildCartResponse(studentId, List.of());
    }

    @Transactional
    public CartResponse clearCart() {
        String studentId = resolveAuthenticatedStudentId();
        cartItemRepository.deleteByStudentId(studentId);
        return buildCartResponse(studentId, List.of());
    }

    @Transactional
    public CartResponse mergeCart(List<Long> courseIds) {
        String studentId = resolveAuthenticatedStudentId();
        List<Long> skipped = new ArrayList<>();

        if (courseIds != null) {
            for (Long courseId : courseIds.stream().distinct().toList()) {
                if (courseId == null) continue;
                if (cartItemRepository.findByStudentIdAndCourseId(studentId, courseId).isPresent()) {
                    continue;
                }
                CourseClientResponse course = fetchCourse(courseId);
                boolean valid = course != null
                        && "PUBLISHED".equalsIgnoreCase(course.getApprovalStatus())
                        && !"CLOSED".equalsIgnoreCase(course.getStatus())
                        && course.getAvailableSeats() > 0
                        && !enrollmentRepository.existsByStudentIdAndCourseIdAndStatusIn(
                                studentId, courseId, ACTIVE_ENROLLMENT_STATUSES);
                if (!valid) {
                    skipped.add(courseId);
                    continue;
                }
                CartItem item = new CartItem();
                item.setStudentId(studentId);
                item.setCourseId(courseId);
                item.setAddedAt(LocalDateTime.now());
                cartItemRepository.save(item);
            }
        }

        return buildCartResponse(studentId, skipped);
    }

    private CourseClientResponse fetchCourse(Long courseId) {
        try {
            return courseClient.getCourseById(courseId);
        } catch (Exception e) {
            return null;
        }
    }

    private CartResponse buildCartResponse(String studentId, List<Long> skippedCourseIds) {
        List<CartItem> savedItems = cartItemRepository.findByStudentIdOrderByAddedAtDesc(studentId);
        List<CartItemResponse> itemResponses = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (CartItem item : savedItems) {
            CourseClientResponse course = fetchCourse(item.getCourseId());
            if (course == null) {
                // Drop deleted courses cleanly
                cartItemRepository.delete(item);
                continue;
            }
            CartItemResponse dto = new CartItemResponse();
            dto.setId(item.getId());
            dto.setCourseId(item.getCourseId());
            dto.setTitle(course.getTitle());
            dto.setInstructor(course.getInstructor());
            dto.setCategory(course.getCategory());
            dto.setThumbnail(course.getThumbnail());
            BigDecimal price = course.getPrice() != null ? course.getPrice() : BigDecimal.ZERO;
            dto.setPrice(price);
            dto.setAvailableSeats(course.getAvailableSeats());
            dto.setStatus(course.getStatus());
            dto.setAddedAt(item.getAddedAt());

            itemResponses.add(dto);
            subtotal = subtotal.add(price);
        }

        BigDecimal rate = taxRate != null ? taxRate : BigDecimal.ZERO;
        BigDecimal taxAmount = subtotal.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        CartResponse response = new CartResponse();
        response.setItems(itemResponses);
        response.setItemCount(itemResponses.size());
        response.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        response.setTaxRate(rate);
        response.setTaxAmount(taxAmount);
        response.setTotal(total);
        response.setSkippedCourseIds(skippedCourseIds);
        return response;
    }
}
