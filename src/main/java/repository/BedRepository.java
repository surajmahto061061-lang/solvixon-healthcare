package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.Bed;
import enums.BedStatus;

import java.util.List;

@Repository
public interface BedRepository extends JpaRepository<Bed, Long> {
    List<Bed> findByClinicId(Long clinicId);
    List<Bed> findByClinicIdAndStatus(Long clinicId, BedStatus status);
    long countByClinicIdAndStatus(Long clinicId, BedStatus status);
}