package entity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "ambulance_locations")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmbulanceLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Kis ambulance ki location hai
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ambulance_id", nullable = false)
    private Ambulance ambulance;

    // GPS coordinates
    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    // Speed (km/h) — optional
    private Double speed;

    // Heading direction — optional
    private Double heading;

    // Kab record hua
    private LocalDateTime recordedAt;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
