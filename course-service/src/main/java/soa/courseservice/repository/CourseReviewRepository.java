package soa.courseservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import soa.courseservice.model.CourseReview;

@Repository
public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    List<CourseReview> findByCourseIdOrderByCreatedAtDesc(Long courseId);

    Optional<CourseReview> findByCourseIdAndStudentId(Long courseId, String studentId);

    boolean existsByCourseIdAndStudentId(Long courseId, String studentId);
}
