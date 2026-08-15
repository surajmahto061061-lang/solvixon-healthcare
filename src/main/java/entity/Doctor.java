package entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "doctors")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(mappedBy = "doctor", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private BankDetails bankDetails;

    private String specialization;
    private String qualification;
    private Integer experienceYears;

    @Column(columnDefinition = "TEXT")
    private String bio;

    private Double consultationFee;

    @Builder.Default
    private Boolean available = true;

    // Doctor ki current location (real-time)
    private Double latitude;
    private Double longitude;

    @ElementCollection
    @CollectionTable(name = "doctor_unavailable_dates",
            joinColumns = @JoinColumn(name = "doctor_id"))
    @Column(name = "unavailable_date")
    @Builder.Default
    private List<LocalDate> unavailableDates = new ArrayList<>();

    @OneToMany(mappedBy = "doctor", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Clinic> clinics = new ArrayList<>();


    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}