package br.ong.sementesamanha.erp.modules.education.application.services;

import br.ong.sementesamanha.erp.shared.exceptions.ResourceNotFoundException;

import br.ong.sementesamanha.erp.modules.education.application.dtos.common.PagedResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.CreateMedicalTreatmentDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.CreateStudentMedicationDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.MedicalTreatmentResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.StudentMedicationResponseDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.UpdateMedicalTreatmentDTO;
import br.ong.sementesamanha.erp.modules.education.application.dtos.student.UpdateStudentMedicationDTO;
import br.ong.sementesamanha.erp.modules.education.domain.entities.MedicalTreatment;
import br.ong.sementesamanha.erp.modules.education.domain.entities.Student;
import br.ong.sementesamanha.erp.modules.education.domain.entities.StudentHealth;
import br.ong.sementesamanha.erp.modules.education.domain.entities.StudentMedication;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.MedicalTreatmentMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.mappers.StudentMedicationMapper;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.MedicalTreatmentRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentMedicationRepository;
import br.ong.sementesamanha.erp.modules.education.infraestructure.repositories.StudentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;

@Service
public class StudentHealthService {

    private final StudentRepository studentRepository;
    private final StudentMedicationRepository medicationRepository;
    private final MedicalTreatmentRepository treatmentRepository;
    private final StudentMedicationMapper medicationMapper;
    private final MedicalTreatmentMapper treatmentMapper;

    public StudentHealthService(StudentRepository studentRepository,
                                StudentMedicationRepository medicationRepository,
                                MedicalTreatmentRepository treatmentRepository,
                                StudentMedicationMapper medicationMapper,
                                MedicalTreatmentMapper treatmentMapper) {
        this.studentRepository = studentRepository;
        this.medicationRepository = medicationRepository;
        this.treatmentRepository = treatmentRepository;
        this.medicationMapper = medicationMapper;
        this.treatmentMapper = treatmentMapper;
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<StudentMedicationResponseDTO> getMedications(Long studentId, Pageable pageable) {
        Page<StudentMedicationResponseDTO> page = medicationRepository
                .findByHealthRecordStudentIdOrderByCreatedAtDesc(studentId, pageable)
                .map(medicationMapper::toDTO);
        return PagedResponseDTO.from(page);
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<MedicalTreatmentResponseDTO> getTreatments(Long studentId, Pageable pageable) {
        Page<MedicalTreatmentResponseDTO> page = treatmentRepository
                .findByHealthRecordStudentIdOrderByCreatedAtDesc(studentId, pageable)
                .map(treatmentMapper::toDTO);
        return PagedResponseDTO.from(page);
    }

    private StudentHealth getOrCreateHealthRecord(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Estudante não encontrado com o id: " + studentId));

        if (student.getHealthRecord() == null) {
            StudentHealth health = new StudentHealth();
            health.setStudent(student);
            student.setHealthRecord(health);
        }
        return student.getHealthRecord();
    }

    @Transactional
    public void addMedication(Long studentId, CreateStudentMedicationDTO dto) {
        StudentHealth health = getOrCreateHealthRecord(studentId);
        
        if (health.getMedications() == null) {
            health.setMedications(new HashSet<>());
        }

        StudentMedication medication = medicationMapper.toEntity(dto);
        medication.setHealthRecord(health);
        health.getMedications().add(medication);

        studentRepository.save(health.getStudent());
    }

    @Transactional
    public void updateMedication(Long studentId, Long medicationId, UpdateStudentMedicationDTO dto) {
        StudentHealth health = getOrCreateHealthRecord(studentId);
        
        if (health.getMedications() != null) {
            StudentMedication medication = health.getMedications().stream()
                    .filter(m -> m.getId() != null && m.getId().equals(medicationId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Medicamento não encontrado com o id: " + medicationId));
            
            medicationMapper.updateEntityFromDto(medication, dto);
            studentRepository.save(health.getStudent());
        }
    }

    @Transactional
    public void removeMedication(Long studentId, Long medicationId) {
        StudentHealth health = getOrCreateHealthRecord(studentId);
        
        if (health.getMedications() != null) {
            boolean removed = health.getMedications().removeIf(m -> m.getId() != null && m.getId().equals(medicationId));
            if (removed) {
                studentRepository.save(health.getStudent());
            } else {
                throw new ResourceNotFoundException("Medicamento não encontrado com o id: " + medicationId);
            }
        }
    }

    @Transactional
    public void addTreatment(Long studentId, CreateMedicalTreatmentDTO dto) {
        StudentHealth health = getOrCreateHealthRecord(studentId);
        
        if (health.getTreatments() == null) {
            health.setTreatments(new HashSet<>());
        }

        MedicalTreatment treatment = treatmentMapper.toEntity(dto);
        treatment.setHealthRecord(health);
        health.getTreatments().add(treatment);

        studentRepository.save(health.getStudent());
    }

    @Transactional
    public void updateTreatment(Long studentId, Long treatmentId, UpdateMedicalTreatmentDTO dto) {
        StudentHealth health = getOrCreateHealthRecord(studentId);
        
        if (health.getTreatments() != null) {
            MedicalTreatment treatment = health.getTreatments().stream()
                    .filter(t -> t.getId() != null && t.getId().equals(treatmentId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Acompanhamento médico não encontrado com o id: " + treatmentId));
            
            treatmentMapper.updateEntityFromDto(treatment, dto);
            studentRepository.save(health.getStudent());
        }
    }

    @Transactional
    public void removeTreatment(Long studentId, Long treatmentId) {
        StudentHealth health = getOrCreateHealthRecord(studentId);
        
        if (health.getTreatments() != null) {
            boolean removed = health.getTreatments().removeIf(t -> t.getId() != null && t.getId().equals(treatmentId));
            if (removed) {
                studentRepository.save(health.getStudent());
            } else {
                throw new ResourceNotFoundException("Acompanhamento médico não encontrado com o id: " + treatmentId);
            }
        }
    }
}
