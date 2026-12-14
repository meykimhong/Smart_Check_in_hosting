package com.uc.systemcheckin.repository;

import com.uc.systemcheckin.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    List<Student> findAllByOrderByNoAscIdAsc();
    Optional<Student> findByStudentId(String studentId);
    boolean existsByStudentId(String studentId);
    boolean existsByStudentIdAndIdNot(String studentId, Long id);
}
