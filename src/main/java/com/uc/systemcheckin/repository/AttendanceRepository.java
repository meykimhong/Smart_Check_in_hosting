package com.uc.systemcheckin.repository;

import com.uc.systemcheckin.model.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
    boolean existsByStudentIdAndAttendanceDate(String studentId, LocalDate attendanceDate);
    List<Attendance> findAllByOrderByCheckInDescIdDesc();
    Optional<Attendance> findByStudentIdAndAttendanceDate(String studentId, LocalDate attendanceDate);

    /** Per-event lookups: a student has at most one row per event. */
    Optional<Attendance> findByStudentIdAndEventId(String studentId, Long eventId);
    long countByEventId(Long eventId);

    @Modifying
    @Query("delete from Attendance a where a.eventId = :eventId")
    int deleteByEventId(@Param("eventId") Long eventId);

    @Modifying
    @Query("delete from Attendance a where a.studentId = :studentId")
    int deleteByStudentId(@Param("studentId") String studentId);

    @Modifying
    @Query("update Attendance a set a.studentId = :newId where a.studentId = :oldId")
    int renameStudentId(@Param("oldId") String oldId, @Param("newId") String newId);
}
