package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.Staff;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffRepository extends JpaRepository<Staff, Long> {
    List<Staff> findByClinicId(Long clinicId);
    Optional<Staff> findByUserId(Long userId);
    List<Staff> findByClinicIdAndActive(Long clinicId, Boolean active);
}
