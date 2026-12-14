package com.uc.systemcheckin.repository;

import com.uc.systemcheckin.model.Registration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {

    java.util.Optional<Registration> findFirstByEventIdAndStudentId(Long eventId, String studentId);

    @Modifying
    @Query("delete from Registration r where r.studentId = :studentId")
    int deleteByStudentId(@Param("studentId") String studentId);

    @Modifying
    @Query("update Registration r set r.studentId = :newId where r.studentId = :oldId")
    int renameStudentId(@Param("oldId") String oldId, @Param("newId") String newId);
}
