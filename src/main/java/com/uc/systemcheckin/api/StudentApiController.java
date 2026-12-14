package com.uc.systemcheckin.api;
import com.uc.systemcheckin.model.Student;
import com.uc.systemcheckin.repository.AttendanceRepository;
import com.uc.systemcheckin.repository.RegistrationRepository;
import com.uc.systemcheckin.repository.StudentRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * REST API for students (HTTP Basic, same admin account as the web UI).
 *
 *   GET    /api/students            list + search / filter / paging
 *   GET    /api/students/{id}       one student
 *   POST   /api/students            create
 *   PUT    /api/students/{id}       update
 *   DELETE /api/students/{id}       delete (also removes the student's attendance + register rows)
 */
@RestController
@RequestMapping("/api/students")
public class StudentApiController {

    private static final int MAX_PAGE_SIZE = 500;

    private final StudentRepository students;
    private final AttendanceRepository attendance;
    private final RegistrationRepository registrations;

    public StudentApiController(StudentRepository students, AttendanceRepository attendance,
                                RegistrationRepository registrations) {
        this.students = students;
        this.attendance = attendance;
        this.registrations = registrations;
    }

    @GetMapping
    public PagedResponse<StudentResponse> list(@RequestParam(defaultValue = "") String q,
                                               @RequestParam(defaultValue = "ALL") String degree,
                                               @RequestParam(defaultValue = "ALL") String college,
                                               @RequestParam(defaultValue = "ALL") String gender,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "40") int size) {
        String query = q.trim().toLowerCase();
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        List<Student> filtered = students.findAllByOrderByNoAscIdAsc().stream()
                .filter(s -> degree.equalsIgnoreCase("ALL") || degree.equalsIgnoreCase(s.getDegree()))
                .filter(s -> college.equalsIgnoreCase("ALL") || college.equalsIgnoreCase(s.getCollege()))
                .filter(s -> gender.equalsIgnoreCase("ALL") || gender.equalsIgnoreCase(s.getGender()))
                .filter(s -> query.isEmpty() || Stream.of(s.getNo(), s.getStudentId(), s.getName(), s.getDegree(),
                                s.getGender(), s.getCollege(), s.getMajor())
                        .filter(Objects::nonNull)
                        .anyMatch(v -> String.valueOf(v).toLowerCase().contains(query)))
                .toList();

        int pages = (int) Math.ceil(filtered.size() / (double) pageSize);
        int current = Math.min(Math.max(page, 1), Math.max(pages, 1));
        int from = Math.min((current - 1) * pageSize, filtered.size());
        int to = Math.min(from + pageSize, filtered.size());

        List<StudentResponse> data = filtered.subList(from, to).stream().map(StudentResponse::of).toList();
        return new PagedResponse<>(filtered.size(), current, pageSize, pages, data);
    }

    /** Data the students page needs for its filters and the "add" form (replaces the old model attributes). */
    @GetMapping("/meta")
    public Map<String, Object> meta() {
        List<Student> all = students.findAll();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", all.size());
        m.put("nextNo", all.stream().map(Student::getNo).filter(Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(0) + 1);
        m.put("degrees", all.stream().map(Student::getDegree).filter(Objects::nonNull).distinct().sorted().toList());
        m.put("colleges", all.stream().map(Student::getCollege).filter(Objects::nonNull).distinct().sorted().toList());
        return m;
    }

    @GetMapping("/{id}")
    public StudentResponse get(@PathVariable Long id) {
        return StudentResponse.of(find(id));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<StudentResponse> create(@Valid @RequestBody StudentRequest req) {
        String sid = req.studentId().trim();
        if (students.existsByStudentId(sid)) {
            throw new ApiException(HttpStatus.CONFLICT, "អត្តលេខ \"" + sid + "\" មានរួចហើយ។");
        }
        Student s = new Student();
        s.setNo(req.no() != null ? req.no() : nextNo());
        apply(s, req, sid);
        Student saved = students.save(s);
        return ResponseEntity.created(URI.create("/api/students/" + saved.getId()))
                .body(StudentResponse.of(saved));
    }

    @PutMapping("/{id}")
    @Transactional
    public StudentResponse update(@PathVariable Long id, @Valid @RequestBody StudentRequest req) {
        Student s = find(id);
        String sid = req.studentId().trim();
        if (students.existsByStudentIdAndIdNot(sid, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "អត្តលេខ \"" + sid + "\" មានរួចហើយ។");
        }
        String oldSid = s.getStudentId();
        if (req.no() != null) s.setNo(req.no());
        apply(s, req, sid);
        Student saved = students.save(s);
        // attendance / register rows reference the student by student_id text — keep them linked
        if (!sid.equals(oldSid)) {
            attendance.renameStudentId(oldSid, sid);
            registrations.renameStudentId(oldSid, sid);
        }
        return StudentResponse.of(saved);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Student s = find(id);
        attendance.deleteByStudentId(s.getStudentId());
        registrations.deleteByStudentId(s.getStudentId());
        students.delete(s);
        return ResponseEntity.noContent().build();
    }

    // ---- helpers ----

    private Student find(Long id) {
        return students.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "រកមិនឃើញនិស្សិត #" + id + " ទេ។"));
    }

    private int nextNo() {
        return students.findAll().stream().map(Student::getNo).filter(Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(0) + 1;
    }

    private void apply(Student s, StudentRequest req, String sid) {
        s.setStudentId(sid);
        s.setName(req.name().trim());
        s.setGender(req.gender().trim().toUpperCase());
        s.setDegree(req.degree().trim());
        s.setCollege(req.college().trim());
        s.setMajor(req.major().trim());
    }
}
