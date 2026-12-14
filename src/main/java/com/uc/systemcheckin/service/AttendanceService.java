package com.uc.systemcheckin.service;

import com.uc.systemcheckin.model.Attendance;
import com.uc.systemcheckin.model.Student;
import com.uc.systemcheckin.repository.AttendanceRepository;
import com.uc.systemcheckin.repository.StudentRepository;
import com.uc.systemcheckin.service.Views.AttendanceRow;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true)
public class AttendanceService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Set<String> STATUSES = Set.of("Present", "Late", "Absent");

    private final AttendanceRepository attendance;
    private final StudentRepository students;
    private final ZoneId zone;

    public AttendanceService(AttendanceRepository attendance, StudentRepository students,
                             @Value("${app.timezone:Asia/Phnom_Penh}") String tz) {
        this.attendance = attendance;
        this.students = students;
        this.zone = ZoneId.of(tz);
    }

    /** All rows joined with their student, newest check-in first. */
    public List<AttendanceRow> allRows() {
        Map<String, Student> byStudentId = new HashMap<>();
        for (Student s : students.findAll()) {
            if (s.getStudentId() != null) byStudentId.put(s.getStudentId().trim(), s);
        }

        List<AttendanceRow> out = new ArrayList<>();
        int idx = 0;
        for (Attendance a : attendance.findAllByOrderByCheckInDescIdDesc()) {
            idx++;
            String sid = a.getStudentId() == null ? "" : a.getStudentId().trim();
            Student s = byStudentId.get(sid);
            String status = a.getStatus() != null && STATUSES.contains(a.getStatus()) ? a.getStatus() : "Present";
            out.add(new AttendanceRow(
                    a.getId(),
                    s != null && s.getNo() != null ? String.valueOf(s.getNo()) : String.valueOf(idx),
                    sid.isEmpty() ? "-" : sid,
                    s != null ? s.getName() : (a.getStudentName() != null && !a.getStudentName().isBlank() ? a.getStudentName() : (sid.isEmpty() ? "និស្សិតមិនស្គាល់" : sid)),
                    s != null ? dash(s.getGender()) : "-",
                    s != null ? dash(s.getDegree()) : "-",
                    s != null ? dash(s.getCollege()) : "-",
                    s != null ? dash(s.getMajor()) : "-",
                    a.getEventId(),
                    dash(a.getEventName()),
                    a.getCheckIn() == null ? "-" : FMT.format(a.getCheckIn().atZone(zone)),
                    a.getCheckOut() == null ? "-" : FMT.format(a.getCheckOut().atZone(zone)),
                    status));
        }
        return out;
    }

    /** Rows of a single event (eventId == null keeps every event). */
    public List<AttendanceRow> forEvent(List<AttendanceRow> rows, Long eventId) {
        if (eventId == null) return rows;
        return rows.stream().filter(r -> eventId.equals(r.eventId())).toList();
    }

    public List<AttendanceRow> filter(List<AttendanceRow> rows, String query, String status) {
        String q = query == null ? "" : query.trim().toLowerCase();
        boolean allStatuses = status == null || status.isBlank() || status.equals("ALL");
        return rows.stream()
                .filter(r -> allStatuses || r.status().equals(status))
                .filter(r -> q.isEmpty() || Stream.of(r.no(), r.studentId(), r.name(), r.gender(), r.degree(),
                                r.college(), r.major(), r.eventName(), r.checkIn(), r.checkOut(), r.status())
                        .anyMatch(v -> v != null && v.toLowerCase().contains(q)))
                .toList();
    }

    public Map<String, Integer> counts(List<AttendanceRow> rows) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("Present", 0);
        m.put("Late", 0);
        m.put("Absent", 0);
        rows.forEach(r -> m.merge(r.status(), 1, Integer::sum));
        return m;
    }

    private static String dash(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }
}
