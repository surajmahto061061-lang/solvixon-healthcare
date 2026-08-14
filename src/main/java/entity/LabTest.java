package entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import enums.LabTestStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "lab_tests", indexes = {
    @Index(name = "idx_labtest_clinic_status", columnList = "clinic_id, status"),
    @Index(name = "idx_labtest_patient",       columnList = "patient_id")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabTest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id")
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "clinic_id")
    private Clinic clinic;

    @Column(nullable = false)
    private String testName;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private LabTestStatus status = LabTestStatus.ORDERED;

    @Column(columnDefinition = "TEXT")
    private String resultSummary;

    private String reportUrl;
    private Double cost;
    private LocalDateTime orderedAt;
    private LocalDateTime completedAt;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}