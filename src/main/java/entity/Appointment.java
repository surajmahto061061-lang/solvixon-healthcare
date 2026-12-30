package entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import enums.AppointmentStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "appointments", indexes = {
    @Index(name = "idx_appt_doctor_date",  columnList = "doctor_id, appointment_date"),
    @Index(name = "idx_appt_patient",      columnList = "patient_id"),
    @Index(name = "idx_appt_razorpay",     columnList = "razorpay_order_id"),
    @Index(name = "idx_appt_status",       columnList = "status")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private User patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne
    @JoinColumn(name = "slot_id", nullable = false)
    private DoctorSlot slot;

    @Column(nullable = false)
    private LocalDate appointmentDate;

    private LocalTime startTime;
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private AppointmentStatus status = AppointmentStatus.PENDING_PAYMENT;

    // `fee` = total the patient pays (doctorFee + platformFee).
    // doctorFee/platformFee record how that total was split at booking time, and
    // razorpayTransferId records the actual Route transfer once money moves to the doctor.
    private Double fee;
    private Double doctorFee;
    private Double platformFee;
    private String razorpayTransferId;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(columnDefinition = "TEXT")
    private String prescription;

    private String paymentId;
    private String razorpayOrderId;

    // Assigned only when payment is CONFIRMED — sequential per doctor per day.
    // Shown at reception ("Token #4") — not set for PENDING_PAYMENT appointments.
    private Integer tokenNumber;

    // true = payment time par nahi hua, system ne cancel kiya
    private Boolean expired;

    private String refundedPaymentId;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}