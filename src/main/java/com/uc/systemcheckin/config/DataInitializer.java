package com.uc.systemcheckin.config;

import com.uc.systemcheckin.model.AdminUser;
import com.uc.systemcheckin.model.Event;
import com.uc.systemcheckin.model.Student;
import com.uc.systemcheckin.repository.AdminUserRepository;
import com.uc.systemcheckin.repository.AttendanceRepository;
import com.uc.systemcheckin.repository.EventRepository;
import com.uc.systemcheckin.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Creates the first admin account and (optionally) demo data on an empty database. */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AdminUserRepository admins;
    private final StudentRepository students;
    private final EventRepository events;
    private final AttendanceRepository attendance;
    private final PasswordEncoder encoder;

    @Value("${app.admin.username:admin}") private String adminUsername;
    @Value("${app.admin.email:}") private String adminEmail;
    @Value("${app.admin.password:admin123}") private String adminPassword;
    @Value("${app.seed-demo:false}") private boolean seedDemo;

    public DataInitializer(AdminUserRepository admins, StudentRepository students,
                           EventRepository events, AttendanceRepository attendance,
                           PasswordEncoder encoder) {
        this.admins = admins;
        this.students = students;
        this.events = events;
        this.attendance = attendance;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        backfillAttendanceNames();
        backfillAttendanceEvents();
        if (admins.count() == 0) {
            AdminUser admin = new AdminUser();
            admin.setUsername(adminUsername);
            admin.setEmail(adminEmail == null || adminEmail.isBlank() ? null : adminEmail);
            admin.setPassword(encoder.encode(adminPassword));
            admin.setRole("ADMIN");
            admins.save(admin);
            log.warn("Created default admin '{}'. Change its password before going to production.", adminUsername);
        }

        if (seedDemo && students.count() == 0 && events.count() == 0) {
            students.save(student(1, "BA-K", "សុខ ដារា", "M", "66-220171", "CoL", "LAW"));
            students.save(student(2, "BA-K", "ចាន់ សុភា", "F", "66-220172", "CoS", "ACC"));
            students.save(student(3, "MA-I", "លឹម វិបុល", "M", "66-220173", "CoS", "FIN"));
            students.save(student(4, "BA-K", "មាស ចិន្ដា", "F", "66-220174", "TSS", "IT"));
            students.save(student(5, "PhD-I", "នូ ឫទ្ធី", "M", "66-220175", "SM", "MGT"));

            Event e = new Event();
            e.setName("ពិធីប្រគល់សញ្ញាបត្រ UC លើកទី២២ ឆ្នាំ២០២៦");
            e.setDate(LocalDate.now().plusDays(14));
            e.setTime("08:00 AM");
            e.setLocation("សាលធំ UC");
            e.setCapacity(700);
            e.setRegistered(0);
            e.setStatus(Event.UPCOMING);
            events.save(e);
            log.info("Seeded demo students and event.");
        }
    }

    /** Fills attendance.student_name for rows saved before that column existed. */
    private void backfillAttendanceNames() {
        java.util.Map<String, String> names = new java.util.HashMap<>();
        for (Student s : students.findAll()) {
            if (s.getStudentId() != null) names.put(s.getStudentId().trim(), s.getName());
        }
        for (var a : attendance.findAll()) {
            if ((a.getStudentName() == null || a.getStudentName().isBlank()) && a.getStudentId() != null) {
                String n = names.get(a.getStudentId().trim());
                if (n != null) {
                    a.setStudentName(n);
                    attendance.save(a);
                }
            }
        }
    }

    /**
     * Legacy rows have event_name but no event_id. Link them to the event with the same name
     * (only when that name is unique, otherwise it is ambiguous and the row is left alone).
     */
    private void backfillAttendanceEvents() {
        java.util.Map<String, java.util.List<Event>> byName = new java.util.HashMap<>();
        for (Event e : events.findAll()) {
            if (e.getName() != null) byName.computeIfAbsent(e.getName().trim(), k -> new java.util.ArrayList<>()).add(e);
        }
        for (var a : attendance.findAll()) {
            if (a.getEventId() != null || a.getEventName() == null) continue;
            var matches = byName.get(a.getEventName().trim());
            if (matches != null && matches.size() == 1) {
                a.setEventId(matches.get(0).getId());
                attendance.save(a);
            }
        }
    }

    private Student student(int no, String degree, String name, String gender,
                            String studentId, String college, String major) {
        Student s = new Student();
        s.setNo(no);
        s.setDegree(degree);
        s.setName(name);
        s.setGender(gender);
        s.setStudentId(studentId);
        s.setCollege(college);
        s.setMajor(major);
        return s;
    }
}
