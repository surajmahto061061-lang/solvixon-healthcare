package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import entity.Invoice;
import enums.InvoiceStatus;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findByPatientId(Long patientId);
    List<Invoice> findByClinicId(Long clinicId);
    List<Invoice> findByClinicIdAndStatus(Long clinicId, InvoiceStatus status);
    List<Invoice> findByClinicIdAndCreatedAtBetween(Long clinicId, LocalDateTime start, LocalDateTime end);

    // FIX #1a — revenue sum in DB, not Java stream
    @Query("SELECT COALESCE(SUM(i.paidAmount), 0) FROM Invoice i " +
           "WHERE i.clinic.id = :clinicId AND i.createdAt BETWEEN :start AND :end")
    Double sumPaidAmountByClinicAndDateRange(
            @Param("clinicId") Long clinicId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}