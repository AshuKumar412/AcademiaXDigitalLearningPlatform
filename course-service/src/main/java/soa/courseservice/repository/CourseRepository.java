package soa.courseservice.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import soa.courseservice.model.Course;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findByInstructorId(String instructorId);

    List<Course> findByApprovalStatusOrderByIdDesc(String approvalStatus);

    @Query("SELECT c FROM Course c WHERE " +
           "(:q IS NULL OR LOWER(c.title) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')) " +
           "OR LOWER(c.instructor) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))) " +
           "AND (:instructor IS NULL OR LOWER(c.instructor) = LOWER(CAST(:instructor AS string)) OR LOWER(c.instructorId) = LOWER(CAST(:instructor AS string))) " +
           "AND (:category IS NULL OR LOWER(c.category) = LOWER(CAST(:category AS string))) " +
           "AND (:availableOnly = false OR (c.status = 'OPEN' AND c.enrolledCount < c.capacity)) " +
           "AND (:publishedOnly = false OR c.approvalStatus = 'PUBLISHED')")
    Page<Course> searchCourses(
            @Param("q") String q,
            @Param("instructor") String instructor,
            @Param("category") String category,
            @Param("availableOnly") boolean availableOnly,
            @Param("publishedOnly") boolean publishedOnly,
            Pageable pageable);

    @Query("SELECT DISTINCT c.category FROM Course c WHERE c.category IS NOT NULL AND TRIM(c.category) <> '' ORDER BY c.category ASC")
    List<String> findDistinctCategories();

    @Modifying
    @Query("UPDATE Course c SET c.enrolledCount = c.enrolledCount + 1 " +
           "WHERE c.id = :id AND c.status = 'OPEN' " +
           "AND (c.enrollmentDeadline IS NULL OR c.enrollmentDeadline > CURRENT_TIMESTAMP) " +
           "AND c.enrolledCount < c.capacity")
    int atomicReserveSeat(@Param("id") Long id);

    @Modifying
    @Query("UPDATE Course c SET c.enrolledCount = c.enrolledCount - 1 " +
           "WHERE c.id = :id AND c.enrolledCount > 0")
    int atomicReleaseSeat(@Param("id") Long id);
}
