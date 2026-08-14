package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import entity.InventoryItem;

import java.util.List;

@Repository
public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    List<InventoryItem> findByClinicId(Long clinicId);
    List<InventoryItem> findByClinicIdAndQuantityLessThanEqual(Long clinicId, Integer quantity);

    // FIX #1b — low stock count in DB, not Java stream
    @Query("SELECT COUNT(i) FROM InventoryItem i " +
           "WHERE i.clinic.id = :clinicId AND i.quantity <= i.reorderLevel")
    long countLowStockByClinicId(@Param("clinicId") Long clinicId);
}