package repository;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.AmbulanceLocation;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmbulanceLocationRepository extends JpaRepository<AmbulanceLocation, Long> {

    // Latest location
    Optional<AmbulanceLocation> findTopByAmbulanceIdOrderByRecordedAtDesc(Long ambulanceId);

    // Location history
    List<AmbulanceLocation> findByAmbulanceIdOrderByRecordedAtDesc(Long ambulanceId);

    // Last N locations
    List<AmbulanceLocation> findTop10ByAmbulanceIdOrderByRecordedAtDesc(Long ambulanceId);
}
