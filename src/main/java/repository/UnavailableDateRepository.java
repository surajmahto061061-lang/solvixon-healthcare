package repository;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.UnavailableDate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface UnavailableDateRepository extends JpaRepository<UnavailableDate, Long> {
    List<UnavailableDate> findByDoctorId(Long doctorId);
    Optional<UnavailableDate> findByDoctorIdAndDate(Long doctorId, LocalDate date);
    void deleteByDoctorIdAndDate(Long doctorId, LocalDate date);
    boolean existsByDoctorIdAndDate(Long doctorId, LocalDate date);
}
