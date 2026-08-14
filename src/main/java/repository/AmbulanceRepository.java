package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.Ambulance;
import enums.AmbulanceStatus;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmbulanceRepository extends JpaRepository<Ambulance, Long> {
    List<Ambulance> findByStatus(AmbulanceStatus status);
    Optional<Ambulance> findByDriverId(Long driverId);
    List<Ambulance> findByActive(boolean active);
    boolean existsByVehicleNumber(String vehicleNumber);
    Optional<Ambulance> findByVehicleNumber(String vehicleNumber);
}
