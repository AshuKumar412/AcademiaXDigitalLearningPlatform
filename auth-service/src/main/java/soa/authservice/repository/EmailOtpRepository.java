package soa.authservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import soa.authservice.model.EmailOtp;

@Repository
public interface EmailOtpRepository extends JpaRepository<EmailOtp, Long> {

    Optional<EmailOtp> findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseOrderByCreatedAtDesc(
            String email, String purpose);

    List<EmailOtp> findByEmailIgnoreCaseAndPurposeAndInvalidatedFalseAndVerifiedAtIsNull(
            String email, String purpose);
}
