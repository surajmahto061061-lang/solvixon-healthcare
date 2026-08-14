package entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "patient_records")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatientRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    // e.g. Lab Report, Prescription, Discharge Summary, Vaccination, Allergy
    @Column(nullable = false)
    private String recordType;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Scanned/uploaded document link
    private String fileUrl;

    private LocalDate recordDate;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
