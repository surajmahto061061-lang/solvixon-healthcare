package entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import enums.BedStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "beds")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Bed {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "clinic_id", nullable = false)
    private Clinic clinic;

    @Column(nullable = false)
    private String bedNumber;

    // e.g. General Ward, ICU, Private Room
    private String ward;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private BedStatus status = BedStatus.AVAILABLE;

    // Currently admitted patient (nullable when bed is free). Only set when the patient
    // is an actual registered app user (rare for walk-in bed admissions).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private User patient;

    // Most bed admissions are walk-in patients with no app account at all — store the
    // name directly rather than forcing a registered User to exist.
    private String walkInPatientName;

    private LocalDateTime admittedAt;
    private LocalDateTime dischargedAt;

    // Doctor/staff sets this when admitting or updates it later — needed to know
    // "kitne patient jaane wale hain" (leaving soon = today or tomorrow).
    private java.time.LocalDate expectedDischargeDate;

    private Double chargePerDay;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}