package entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "doctor_slots",
       uniqueConstraints = @UniqueConstraint(columnNames = {"doctor_id", "date", "slot_number"}),
       indexes = {
           @Index(name = "idx_slot_doctor_date", columnList = "doctor_id, date"),
           @Index(name = "idx_slot_booked",      columnList = "doctor_id, date, is_booked")
       })
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoctorSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    @Builder.Default
    private Boolean isBooked = false;

    @Builder.Default
    private Boolean isAvailable = true;

    private Integer slotNumber;

    @CreationTimestamp
    private LocalDateTime createdAt;
}