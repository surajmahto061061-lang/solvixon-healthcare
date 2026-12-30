package repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import entity.Doctor;
import enums.ApprovalStatus;

import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    Optional<Doctor> findByUserId(Long userId);

    @Query("""
        SELECT d FROM Doctor d JOIN FETCH d.user u
        WHERE u.approvalStatus = enums.ApprovalStatus.APPROVED
          AND u.role = enums.Role.DOCTOR
          AND (:specialization IS NULL OR LOWER(d.specialization) = LOWER(CAST(:specialization AS string)))
          AND (:available IS NULL OR d.available = :available)
          AND (:q IS NULL OR LOWER(u.name) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
                          OR LOWER(d.specialization) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')))
        """)
    Page<Doctor> findApprovedDoctors(@Param("specialization") String specialization,
                                      @Param("available") Boolean available,
                                      @Param("q") String q,
                                      Pageable pageable);


    @Query("SELECT DISTINCT d.specialization FROM Doctor d WHERE d.specialization IS NOT NULL AND d.user.role = enums.Role.DOCTOR AND d.user.approvalStatus = enums.ApprovalStatus.APPROVED")
    List<String> findAllSpecializations();

    List<Doctor> findByAvailable(Boolean available);

    @Modifying
    @Query("UPDATE Doctor d SET d.available = :available WHERE d.user.id = :userId")
    int updateAvailabilityByUserId(@Param("userId") Long userId, @Param("available") Boolean available);

    @Query("SELECT d FROM Doctor d WHERE d.user.approvalStatus = 'APPROVED' AND d.available = true AND d.specialization = :spec")
    List<Doctor> findAvailableBySpecialization(@Param("spec") String specialization);
}