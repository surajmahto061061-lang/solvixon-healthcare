package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.BankDetails;

import java.util.Optional;

@Repository
public interface BankDetailsRepository extends JpaRepository<BankDetails, Long> {
    Optional<BankDetails> findByDoctorId(Long doctorId);
    boolean existsByDoctorId(Long doctorId);
    Optional<BankDetails> findByRazorpayAccountId(String razorpayAccountId);
}