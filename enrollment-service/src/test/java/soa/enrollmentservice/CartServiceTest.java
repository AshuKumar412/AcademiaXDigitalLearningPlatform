package soa.enrollmentservice;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.enrollmentservice.client.CourseClient;
import soa.enrollmentservice.dto.CartResponse;
import soa.enrollmentservice.dto.CourseClientResponse;
import soa.enrollmentservice.model.CartItem;
import soa.enrollmentservice.repository.CartItemRepository;
import soa.enrollmentservice.repository.EnrollmentRepository;
import soa.enrollmentservice.service.CartService;

class CartServiceTest {

    private CartItemRepository cartItemRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseClient courseClient;
    private CartService cartService;

    @BeforeEach
    void setUp() {
        cartItemRepository = mock(CartItemRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        courseClient = mock(CourseClient.class);
        cartService = new CartService(cartItemRepository, enrollmentRepository, courseClient);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "student@uni.edu",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))
                )
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private CourseClientResponse makeCourse(Long id, String title, BigDecimal price, int seats, String status) {
        CourseClientResponse c = new CourseClientResponse();
        c.setId(id);
        c.setTitle(title);
        c.setInstructor("Dr. Smith");
        c.setPrice(price);
        c.setAvailableSeats(seats);
        c.setStatus(status);
        c.setApprovalStatus("PUBLISHED"); // default to published for test validity
        return c;
    }

    @Test
    void testAddItem_ComputesSubtotalAndTax() {
        CourseClientResponse course = makeCourse(1L, "DBMS", new BigDecimal("1000.00"), 10, "OPEN");
        when(courseClient.getCourseById(1L)).thenReturn(course);
        when(cartItemRepository.findByStudentIdAndCourseId("student@uni.edu", 1L)).thenReturn(Optional.empty());
        when(enrollmentRepository.existsByStudentIdAndCourseIdAndStatusIn(eq("student@uni.edu"), eq(1L), anyList()))
                .thenReturn(false);

        CartItem saved = new CartItem();
        saved.setId(10L);
        saved.setStudentId("student@uni.edu");
        saved.setCourseId(1L);
        when(cartItemRepository.findByStudentIdOrderByAddedAtDesc("student@uni.edu")).thenReturn(List.of(saved));

        CartResponse response = cartService.addItem(1L);

        assertEquals(1, response.getItemCount());
        assertEquals(new BigDecimal("1000.00"), response.getSubtotal());
        assertEquals(new BigDecimal("180.00"), response.getTaxAmount());
        assertEquals(new BigDecimal("1180.00"), response.getTotal());
    }

    @Test
    void testMergeCart_DeduplicatesAndSkipsClosedOrFullCourses() {
        CourseClientResponse openCourse = makeCourse(1L, "DBMS", new BigDecimal("500.00"), 5, "OPEN");
        CourseClientResponse closedCourse = makeCourse(2L, "OS", new BigDecimal("500.00"), 5, "CLOSED");
        CourseClientResponse fullCourse = makeCourse(3L, "CN", new BigDecimal("500.00"), 0, "OPEN");

        when(courseClient.getCourseById(1L)).thenReturn(openCourse);
        when(courseClient.getCourseById(2L)).thenReturn(closedCourse);
        when(courseClient.getCourseById(3L)).thenReturn(fullCourse);
        when(cartItemRepository.findByStudentIdAndCourseId(eq("student@uni.edu"), anyLong()))
                .thenReturn(Optional.empty());
        when(enrollmentRepository.existsByStudentIdAndCourseIdAndStatusIn(eq("student@uni.edu"), anyLong(), anyList()))
                .thenReturn(false);

        CartItem saved = new CartItem();
        saved.setId(11L);
        saved.setStudentId("student@uni.edu");
        saved.setCourseId(1L);
        when(cartItemRepository.findByStudentIdOrderByAddedAtDesc("student@uni.edu")).thenReturn(List.of(saved));

        CartResponse response = cartService.mergeCart(List.of(1L, 1L, 2L, 3L));

        verify(cartItemRepository, times(1)).save(any(CartItem.class));
        assertEquals(1, response.getItemCount());
        assertEquals(List.of(2L, 3L), response.getSkippedCourseIds());
    }

    @Test
    void testAddItem_BlocksUnpublishedCourse() {
        CourseClientResponse draftCourse = makeCourse(4L, "Draft Course", new BigDecimal("500.00"), 10, "OPEN");
        draftCourse.setApprovalStatus("DRAFT");

        when(courseClient.getCourseById(4L)).thenReturn(draftCourse);
        when(cartItemRepository.findByStudentIdAndCourseId("student@uni.edu", 4L)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> cartService.addItem(4L));
        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void testGetCart_IsolatedPerAuthenticatedStudent() {
        when(cartItemRepository.findByStudentIdOrderByAddedAtDesc("student@uni.edu")).thenReturn(List.of());
        CartResponse resp = cartService.getCart();
        assertEquals(0, resp.getItemCount());
        verify(cartItemRepository).findByStudentIdOrderByAddedAtDesc("student@uni.edu");
        verify(cartItemRepository, never()).findByStudentIdOrderByAddedAtDesc("other@uni.edu");
    }
}
