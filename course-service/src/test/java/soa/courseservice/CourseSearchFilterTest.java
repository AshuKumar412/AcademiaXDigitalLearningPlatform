package soa.courseservice;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import soa.courseservice.client.UserClient;
import soa.courseservice.dto.CourseSearchResponse;
import soa.courseservice.model.Course;
import soa.courseservice.repository.CourseRepository;
import soa.courseservice.service.CourseService;

class CourseSearchFilterTest {

    private CourseRepository courseRepository;
    private CourseService courseService;

    @BeforeEach
    void setup() {
        courseRepository = Mockito.mock(CourseRepository.class);
        UserClient userClient = Mockito.mock(UserClient.class);
        courseService = new CourseService(courseRepository, userClient);
    }

    private Course sampleCourse(Long id, String title, String instructor, String category, int cap, int enrolled) {
        Course c = new Course();
        c.setId(id);
        c.setTitle(title);
        c.setInstructor(instructor);
        c.setInstructorId("INS001");
        c.setCategory(category);
        c.setCapacity(cap);
        c.setEnrolledCount(enrolled);
        c.setStatus("OPEN");
        return c;
    }

    @Test
    void searchByTitle_caseInsensitive_returnsMatchingCourses() {
        Course c = sampleCourse(1L, "Distributed Systems", "Dr. Amit Sharma", "Computer Science", 30, 5);
        when(courseRepository.searchCourses(eq("distributed"), eq(null), eq(null), eq(false), anyBoolean(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(c)));

        CourseSearchResponse res = courseService.searchCourses("  distributed ", null, null, false, "title", "asc", 0, 12);

        assertEquals(1, res.getContent().size());
        assertEquals("Distributed Systems", res.getContent().get(0).getTitle());
        assertEquals(25, res.getContent().get(0).getAvailableSeats());
        assertEquals("Computer Science", res.getContent().get(0).getCategory());
    }

    @Test
    void filterByInstructorAndCategory_returnsFilteredResults() {
        Course c = sampleCourse(2L, "Linear Algebra", "Dr. Rao", "Mathematics", 40, 10);
        when(courseRepository.searchCourses(eq(null), eq("Dr. Rao"), eq("Mathematics"), eq(true), anyBoolean(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(c)));

        CourseSearchResponse res = courseService.searchCourses(null, "Dr. Rao", "Mathematics", true, "title", "desc", 0, 10);

        assertEquals(1, res.getTotalElements());
        assertEquals("Dr. Rao", res.getContent().get(0).getInstructor());
    }

    @Test
    void emptySearchResult_returnsEmptyPageSafely() {
        when(courseRepository.searchCourses(eq("nonexistent"), eq(null), eq(null), eq(false), anyBoolean(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        CourseSearchResponse res = courseService.searchCourses("nonexistent", null, null, false, "title", "asc", 0, 12);

        assertNotNull(res);
        assertTrue(res.getContent().isEmpty());
        assertEquals(0, res.getTotalElements());
    }

    @Test
    void invalidPagination_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class,
                () -> courseService.searchCourses(null, null, null, false, "title", "asc", -1, 12));
        assertThrows(IllegalArgumentException.class,
                () -> courseService.searchCourses(null, null, null, false, "title", "asc", 0, 0));
    }

    @Test
    void getCategories_returnsDistinctCategories() {
        when(courseRepository.findDistinctCategories()).thenReturn(List.of("Computer Science", "Mathematics"));
        List<String> cats = courseService.getCategories();
        assertEquals(2, cats.size());
    }
}
