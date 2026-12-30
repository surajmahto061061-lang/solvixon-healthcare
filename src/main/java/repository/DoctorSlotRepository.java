package repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import entity.DoctorSlot;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorSlotRepository extends JpaRepository<DoctorSlot, Long> {
    List<DoctorSlot> findByDoctorIdAndDate(Long doctorId, LocalDate date);

    List<DoctorSlot> findByDoctorIdAndDateAndIsBooked(Long doctorId, LocalDate date, Boolean isBooked);

    List<DoctorSlot> findByDoctorIdAndDateAndIsAvailable(Long doctorId, LocalDate date, Boolean isAvailable);

    Optional<DoctorSlot> findByDoctorIdAndDateAndSlotNumber(Long doctorId, LocalDate date, Integer slotNumber);

    @Query("SELECT s FROM DoctorSlot s WHERE s.doctor.id = :doctorId AND s.date BETWEEN :from AND :to")
    List<DoctorSlot> findByDoctorIdAndDateBetween(
            @Param("doctorId") Long doctorId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    void deleteByDoctorIdAndDate(Long doctorId, LocalDate date);

    // Row lock: ek slot par ek time par ek hi booking chale
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM DoctorSlot s WHERE s.id = :id")
    Optional<DoctorSlot> findByIdForUpdate(@Param("id") Long id);
}