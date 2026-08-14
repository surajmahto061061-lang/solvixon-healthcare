package repository;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.AmbulanceBooking;
import enums.BookingStatus;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmbulanceBookingRepository extends JpaRepository<AmbulanceBooking, Long> {
    Page<AmbulanceBooking> findByPatientId(Long patientId, Pageable pageable);
    List<AmbulanceBooking> findByAmbulanceId(Long ambulanceId);
    List<AmbulanceBooking> findByStatus(BookingStatus status);
    Optional<AmbulanceBooking> findByIdAndPatientId(Long id, Long patientId);
}
