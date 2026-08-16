package entity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import enums.BookingStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "ambulance_bookings")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmbulanceBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ambulance_id", nullable = false)
    private Ambulance ambulance;

    // Patient ki pickup location
    @Column(columnDefinition = "TEXT")
    private String pickupAddress;

    private Double pickupLat;
    private Double pickupLng;

    // Destination (hospital etc.)
    private String destinationAddress;
    private Double destinationLat;
    private Double destinationLng;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private BookingStatus status = BookingStatus.PENDING;

    private LocalDateTime requestedAt;
    private LocalDateTime dispatchedAt;
    private LocalDateTime completedAt;

    @CreationTimestamp
    private LocalDateTime createdAt;
}