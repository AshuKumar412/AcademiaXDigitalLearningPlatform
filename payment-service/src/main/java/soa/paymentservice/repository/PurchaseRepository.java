package soa.paymentservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import soa.paymentservice.model.Purchase;

@Repository
public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    Optional<Purchase> findByIdempotencyKey(String idempotencyKey);

    Optional<Purchase> findByUtrNumber(String utrNumber);

    boolean existsByUtrNumber(String utrNumber);

    Optional<Purchase> findByEnrollmentId(Long enrollmentId);

    List<Purchase> findByStudentIdOrderByCreatedAtDesc(String studentId);

    List<Purchase> findByStatusOrderBySubmittedAtAsc(String status);

    List<Purchase> findByCourseIdInAndStatus(List<Long> courseIds, String status);
}
