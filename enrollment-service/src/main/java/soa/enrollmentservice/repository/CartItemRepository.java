package soa.enrollmentservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import soa.enrollmentservice.model.CartItem;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByStudentIdOrderByAddedAtDesc(String studentId);

    Optional<CartItem> findByStudentIdAndCourseId(String studentId, Long courseId);

    void deleteByStudentIdAndCourseId(String studentId, Long courseId);

    void deleteByStudentId(String studentId);
}
