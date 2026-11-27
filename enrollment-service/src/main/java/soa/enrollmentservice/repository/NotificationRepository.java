package soa.enrollmentservice.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import soa.enrollmentservice.model.Notification;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdInOrderByCreatedAtDesc(Collection<String> userIds);

    long countByUserIdInAndIsReadFalse(Collection<String> userIds);

    boolean existsByReferenceKey(String referenceKey);
}
