package repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import entity.Appointment;
import enums.AppointmentStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    Page<Appointment> findByPatientId(Long patientId, Pageable pageable);

    Page<Appointment> findByDoctorId(Long doctorId, Pageable pageable);

    List<Appointment> findByDoctorIdAndAppointmentDate(Long doctorId, LocalDate date);

    @Query("SELECT a FROM Appointment a WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date")
    List<Appointment> findByDoctorIdAndDate(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);

    @Query("SELECT a FROM Appointment a WHERE a.doctor.id = :doctorId " +
           "AND a.appointmentDate BETWEEN :from AND :to")
    List<Appointment> findByDoctorIdAndDateBetween(
            @Param("doctorId") Long doctorId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    long countByDoctorId(Long doctorId);

    long countByPatientIdAndStatus(Long patientId, AppointmentStatus status);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date")
    long countByDoctorIdAndDate(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);

    long countByDoctorIdAndStatus(Long doctorId, AppointmentStatus status);

    // FIX #2 — live queue count in DB, not Java stream
    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.doctor.id = :doctorId " +
           "AND a.appointmentDate = :date AND a.status IN ('CONFIRMED', 'PENDING_PAYMENT')")
    long countLiveQueue(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);

    @Query("SELECT SUM(a.fee) FROM Appointment a WHERE a.doctor.id = :doctorId AND a.status = 'COMPLETED'")
    Double sumEarningsByDoctorId(@Param("doctorId") Long doctorId);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.doctor.id = :doctorId " +
           "AND a.appointmentDate = :date AND a.status <> 'CANCELLED' " +
           "AND a.createdAt < :createdAt")
    long countAheadInQueue(
            @Param("doctorId") Long doctorId,
            @Param("date") LocalDate date,
            @Param("createdAt") LocalDateTime createdAt);

    Optional<Appointment> findByRazorpayOrderId(String razorpayOrderId);

    @Query("SELECT COUNT(DISTINCT a.patient.id) FROM Appointment a WHERE a.doctor.id = :doctorId")
    long countDistinctPatientsByDoctorId(@Param("doctorId") Long doctorId);

    @Query("SELECT COUNT(DISTINCT a.patient.id) FROM Appointment a " +
           "WHERE a.doctor.id = :doctorId AND a.appointmentDate BETWEEN :from AND :to")
    long countPatientsByDoctorIdAndDateRange(
            @Param("doctorId") Long doctorId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    // Get max token number for a doctor on a date (for sequential token generation)
    @Query("SELECT COALESCE(MAX(a.tokenNumber), 0) FROM Appointment a WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date AND a.status = 'CONFIRMED'")
    Integer getMaxTokenNumber(@Param("doctorId") Long doctorId, @Param("date") java.time.LocalDate date);

    // Count confirmed appointments ahead in queue (lower token = earlier)
    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date AND a.status = 'CONFIRMED' AND a.tokenNumber < :tokenNumber")
    long countAheadByToken(@Param("doctorId") Long doctorId, @Param("date") java.time.LocalDate date, @Param("tokenNumber") Integer tokenNumber);

    // Find by date for doctor (for bydate filter)
    @Query("SELECT a FROM Appointment a WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date ORDER BY a.startTime")
    List<Appointment> findByDoctorIdAndDateOrdered(@Param("doctorId") Long doctorId, @Param("date") java.time.LocalDate date);

    @Query("SELECT a.id FROM Appointment a WHERE a.status = enums.AppointmentStatus.PENDING_PAYMENT AND a.createdAt < :cutoff")
    List<Long> findUnpaidIds(@Param("cutoff") LocalDateTime cutoff);
}