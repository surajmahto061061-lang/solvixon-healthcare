package repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import entity.PatientRecord;

import java.util.List;

@Repository
public interface PatientRecordRepository extends JpaRepository<PatientRecord, Long> {
    List<PatientRecord> findByPatientIdOrderByRecordDateDesc(Long patientId);
    List<PatientRecord> findByPatientIdAndRecordType(Long patientId, String recordType);
}
