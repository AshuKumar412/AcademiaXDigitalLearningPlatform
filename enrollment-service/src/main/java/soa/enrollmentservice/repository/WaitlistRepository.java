package soa.enrollmentservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import soa.enrollmentservice.model.WaitlistEntry;

import java.util.List;
import java.util.Optional;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {

    List<WaitlistEntry> findByCourseIdAndStatusOrderByPositionAsc(Long courseId, String status);

    Optional<WaitlistEntry> findByCourseIdAndStudentId(Long courseId, String studentId);

    Optional<WaitlistEntry> findByCourseIdAndStudentIdAndStatus(Long courseId, String studentId, String status);

    @Query("SELECT COALESCE(MAX(w.position), 0) FROM WaitlistEntry w WHERE w.courseId = :courseId AND w.status = 'WAITING'")
    Integer findMaxPositionByCourseId(@Param("courseId") Long courseId);

    boolean existsByCourseIdAndStudentIdAndStatus(Long courseId, String studentId, String status);
}
