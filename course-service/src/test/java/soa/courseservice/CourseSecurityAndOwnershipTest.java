package soa.courseservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import soa.courseservice.client.EnrollmentClient;
import soa.courseservice.client.UserClient;
import soa.courseservice.dto.CourseContentResponse;
import soa.courseservice.dto.CourseRequest;
import soa.courseservice.dto.CourseResponse;
import soa.courseservice.dto.UserResponse;
import soa.courseservice.exception.CourseNotFoundException;
import soa.courseservice.model.Course;
import soa.courseservice.repository.CourseRepository;
import soa.courseservice.service.CourseService;

class CourseSecurityAndOwnershipTest {

    private CourseRepository courseRepository;
    private UserClient userClient;
    private EnrollmentClient enrollmentClient;
    private CourseService courseService;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        userClient = mock(UserClient.class);
        enrollmentClient = mock(EnrollmentClient.class);
        courseService = new CourseService(courseRepository, userClient, enrollmentClient);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String username, String role) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void testCreateCourse_InstructorIdBoundToAuthenticatedUser() {
        authenticateAs("prof_rahul", "INSTRUCTOR");

        CourseRequest request = new CourseRequest();
        request.setTitle("Cloud Computing");
        request.setInstructor("Prof. Rahul");
        // Attacker attempts to forge instructorId to another instructor
        request.setInstructorId("prof_smith");
        request.setCapacity(40);

        // Mock User Service returning the authenticated instructor's details
        UserResponse instructorUser = new UserResponse();
        instructorUser.setUserId("prof_rahul");
        instructorUser.setName("Prof. Rahul Verified");
        instructorUser.setRole("INSTRUCTOR");
        when(userClient.getUserById("prof_rahul")).thenReturn(org.springframework.http.ResponseEntity.ok(instructorUser));

        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> {
            Course c = inv.getArgument(0);
            c.setId(101L);
            return c;
        });

        CourseResponse response = courseService.createCourse(request);

        assertNotNull(response);
        // Must be bound to prof_rahul, NOT prof_smith!
        assertEquals("prof_rahul", response.getInstructorId());
        // Name must come from User Service, not request body
        assertEquals("Prof. Rahul Verified", response.getInstructor());
        // Verify lookup was for the authenticated user
        verify(userClient).getUserById("prof_rahul");
    }

    @Test
    void testUpdateCourse_OwnCourse_Succeeds() {
        authenticateAs("prof_rahul", "INSTRUCTOR");

        Course course = new Course();
        course.setId(1L);
        course.setTitle("Old Title");
        course.setInstructorId("prof_rahul");
        course.setCapacity(30);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> inv.getArgument(0));

        CourseRequest updateRequest = new CourseRequest();
        updateRequest.setTitle("New Title");
        updateRequest.setCapacity(35);

        CourseResponse response = courseService.updateCourse(1L, updateRequest);

        assertEquals("New Title", response.getTitle());
        assertEquals(35, response.getCapacity());
    }

    @Test
    void testUpdateCourse_AnotherInstructorsCourse_ThrowsAccessDenied() {
        authenticateAs("prof_intruder", "INSTRUCTOR");

        Course course = new Course();
        course.setId(1L);
        course.setTitle("Original Title");
        course.setInstructorId("prof_rahul"); // belongs to prof_rahul
        course.setCapacity(30);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));

        CourseRequest updateRequest = new CourseRequest();
        updateRequest.setTitle("Hacked Title");

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () -> courseService.updateCourse(1L, updateRequest));
        assertEquals("Instructors can only modify their own courses", ex.getMessage());
        verify(courseRepository, never()).save(any());
    }

    @Test
    void testDeleteCourse_AnotherInstructorsCourse_ThrowsAccessDenied() {
        authenticateAs("prof_intruder", "INSTRUCTOR");

        Course course = new Course();
        course.setId(1L);
        course.setInstructorId("prof_rahul");

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () -> courseService.deleteCourse(1L));
        assertEquals("Instructors can only delete their own courses", ex.getMessage());
        verify(courseRepository, never()).delete(any());
    }

    @Test
    void testGetCoursesByInstructor_AnotherInstructor_ThrowsAccessDenied() {
        authenticateAs("prof_intruder", "INSTRUCTOR");

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () -> courseService.getCoursesByInstructor("prof_rahul"));
        assertEquals("Instructors can only view courses they manage", ex.getMessage());
    }

    @Test
    void testUpdateCourse_AdminCanUpdateAnyCourse() {
        authenticateAs("admin_user", "ADMIN");

        Course course = new Course();
        course.setId(2L);
        course.setTitle("Original Title");
        course.setInstructorId("prof_rahul");
        course.setCapacity(20);

        when(courseRepository.findById(2L)).thenReturn(Optional.of(course));
        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> inv.getArgument(0));

        CourseRequest updateRequest = new CourseRequest();
        updateRequest.setTitle("Admin Modified Title");
        updateRequest.setCapacity(50);

        CourseResponse response = courseService.updateCourse(2L, updateRequest);

        assertNotNull(response);
        assertEquals("Admin Modified Title", response.getTitle());
        assertEquals(50, response.getCapacity());
        verify(courseRepository).save(any(Course.class));
    }

    @Test
    void testDeleteCourse_AdminCanDeleteAnyCourse() {
        authenticateAs("admin_user", "ADMIN");

        Course course = new Course();
        course.setId(3L);
        course.setTitle("Course To Delete");
        course.setInstructorId("prof_rahul");

        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));

        courseService.deleteCourse(3L);

        verify(courseRepository).delete(course);
    }

    @Test
    void testCreateCourse_AdminCanAssignInstructor() {
        authenticateAs("admin_user", "ADMIN");

        // Mock User Service returning the instructor's details
        UserResponse instructorUser = new UserResponse();
        instructorUser.setUserId("prof_assigned");
        instructorUser.setName("Prof. Assigned Verified");
        instructorUser.setRole("INSTRUCTOR");
        when(userClient.getUserById("prof_assigned")).thenReturn(org.springframework.http.ResponseEntity.ok(instructorUser));

        CourseRequest request = new CourseRequest();
        request.setTitle("Advanced Algorithms");
        request.setInstructor("Prof. Assigned");
        request.setInstructorId("prof_assigned");
        request.setCapacity(45);

        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> {
            Course c = inv.getArgument(0);
            c.setId(102L);
            return c;
        });

        CourseResponse response = courseService.createCourse(request);

        assertNotNull(response);
        assertEquals("prof_assigned", response.getInstructorId());
        assertEquals("Advanced Algorithms", response.getTitle());
        // Name must come from User Service
        assertEquals("Prof. Assigned Verified", response.getInstructor());
        verify(userClient).getUserById("prof_assigned");
    }

    @Test
    void testGetCourseById_UnpublishedCoursesReturn404ToPublicAndStudent() {
        SecurityContextHolder.clearContext();

        for (String status : List.of("DRAFT", "SUBMITTED", "REJECTED")) {
            Course course = new Course();
            course.setId(50L);
            course.setTitle("Hidden Course " + status);
            course.setInstructorId("prof_rahul");
            course.setApprovalStatus(status);
            course.setRejectionReason("Internal admin note");
            when(courseRepository.findById(50L)).thenReturn(Optional.of(course));

            assertThrows(CourseNotFoundException.class, () -> courseService.getCourseById(50L));

            authenticateAs("student1", "STUDENT");
            assertThrows(CourseNotFoundException.class, () -> courseService.getCourseById(50L));
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void testGetCourseById_DraftCourseHiddenFromOtherInstructor_VisibleToOwnerAndAdmin() {
        Course course = new Course();
        course.setId(51L);
        course.setTitle("Draft Course");
        course.setInstructorId("prof_owner");
        course.setApprovalStatus("REJECTED");
        course.setRejectionReason("Needs detailed syllabus");
        when(courseRepository.findById(51L)).thenReturn(Optional.of(course));

        authenticateAs("prof_other", "INSTRUCTOR");
        assertThrows(CourseNotFoundException.class, () -> courseService.getCourseById(51L));

        authenticateAs("prof_owner", "INSTRUCTOR");
        CourseResponse ownerView = courseService.getCourseById(51L);
        assertEquals("Needs detailed syllabus", ownerView.getRejectionReason());

        authenticateAs("admin_user", "ADMIN");
        CourseResponse adminView = courseService.getCourseById(51L);
        assertEquals("Needs detailed syllabus", adminView.getRejectionReason());
    }

    @Test
    void testGetAllCourses_PublicCallerSeesOnlyPublishedWithoutRejectionReason() {
        SecurityContextHolder.clearContext();

        Course pub = new Course();
        pub.setId(1L);
        pub.setTitle("Published Course");
        pub.setApprovalStatus("PUBLISHED");
        pub.setRejectionReason("Old note");

        Course draft = new Course();
        draft.setId(2L);
        draft.setTitle("Draft Course");
        draft.setApprovalStatus("DRAFT");

        Course rejected = new Course();
        rejected.setId(3L);
        rejected.setTitle("Rejected Course");
        rejected.setApprovalStatus("REJECTED");

        when(courseRepository.findAll()).thenReturn(List.of(pub, draft, rejected));

        List<CourseResponse> publicList = courseService.getAllCourses();
        assertEquals(1, publicList.size());
        assertEquals("Published Course", publicList.get(0).getTitle());
        assertNull(publicList.get(0).getRejectionReason());
    }

    @Test
    void testProtectedContent_RequiresEnrollmentOrOwnerOrAdmin() {
        Course course = new Course();
        course.setId(77L);
        course.setTitle("Protected Course");
        course.setInstructor("Prof. Owner");
        course.setInstructorId("prof_owner");
        course.setApprovalStatus("PUBLISHED");
        course.setSyllabus("Week 1: Security\nWeek 2: Microservices");
        course.setDuration("4 weeks");
        when(courseRepository.findById(77L)).thenReturn(Optional.of(course));

        // Unenrolled student -> 403 AccessDeniedException
        authenticateAs("student_unenrolled", "STUDENT");
        when(enrollmentClient.hasEnrolledAccess(77L, "student_unenrolled")).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> courseService.getProtectedCourseContent(77L));

        // Enrolled student -> access granted
        authenticateAs("student_enrolled", "STUDENT");
        when(enrollmentClient.hasEnrolledAccess(77L, "student_enrolled")).thenReturn(true);
        CourseContentResponse studentContent = courseService.getProtectedCourseContent(77L);
        assertTrue(studentContent.isAccessGranted());
        assertEquals("ENROLLED_STUDENT", studentContent.getAccessRole());
        assertEquals("Week 1: Security\nWeek 2: Microservices", studentContent.getSyllabus());

        // Owning instructor -> access granted
        authenticateAs("prof_owner", "INSTRUCTOR");
        CourseContentResponse ownerContent = courseService.getProtectedCourseContent(77L);
        assertTrue(ownerContent.isAccessGranted());
        assertEquals("INSTRUCTOR", ownerContent.getAccessRole());

        // Admin -> access granted
        authenticateAs("admin_user", "ADMIN");
        CourseContentResponse adminContent = courseService.getProtectedCourseContent(77L);
        assertTrue(adminContent.isAccessGranted());
        assertEquals("ADMIN", adminContent.getAccessRole());
    }
}
