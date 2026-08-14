package entity;



import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "unavailable_dates",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"doctor_id", "date"}))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnavailableDate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(nullable = false)
    private LocalDate date;

    private String reason;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
