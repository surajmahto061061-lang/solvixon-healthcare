package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import entity.LabTest;

import java.util.List;

@Repository
public interface LabTestRepository extends JpaRepository<LabTest, Long> {

    List<LabTest> findByPatientId(Long patientId);
    List<LabTest> findByDoctorId(Long doctorId);
    List<LabTest> findByClinicId(Long clinicId);

    // FIX #1c — pending lab test count in DB, not Java stream
    @Query("SELECT COUNT(t) FROM LabTest t " +
           "WHERE t.clinic.id = :clinicId AND t.status NOT IN ('COMPLETED', 'CANCELLED')")
    long countPendingByClinicId(@Param("clinicId") Long clinicId);
}