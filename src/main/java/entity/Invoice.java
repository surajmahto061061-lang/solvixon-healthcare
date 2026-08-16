package entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import enums.InvoiceStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "invoices", indexes = {
    @Index(name = "idx_invoice_clinic_createdat", columnList = "clinic_id, created_at"),
    @Index(name = "idx_invoice_patient",          columnList = "patient_id")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "clinic_id")
    private Clinic clinic;

    @Column(nullable = false)
    private Double totalAmount;

    @Builder.Default
    private Double doctorShare = 0.0;

    @Builder.Default
    private Double clinicShare = 0.0;

    @Builder.Default
    private Double platformFee = 0.0;

    @Builder.Default
    private Double paidAmount = 0.0;

    private String paymentMethod;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private InvoiceStatus status = InvoiceStatus.PENDING;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}