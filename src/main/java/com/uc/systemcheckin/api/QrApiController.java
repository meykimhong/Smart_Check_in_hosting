package com.uc.systemcheckin.api;

import com.uc.systemcheckin.model.Event;
import com.uc.systemcheckin.model.Student;
import com.uc.systemcheckin.repository.EventRepository;
import com.uc.systemcheckin.repository.StudentRepository;
import com.uc.systemcheckin.service.QrService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Server-side QR generation.
 *
 *   GET /api/qr/student/{id}.png?eventId=&mode=id_only|json_compact&size=256&download=false
 *   GET /api/qr/payload/{id}?eventId=&mode=      {"payload": "..."}   text encoded in the QR
 *   GET /api/qr/zip?eventId=&mode=&q=            ZIP of PNGs for every student matching q
 */
@RestController
@RequestMapping("/api/qr")
public class QrApiController {

    private final StudentRepository students;
    private final EventRepository events;
    private final QrService qr;

    public QrApiController(StudentRepository students, EventRepository events, QrService qr) {
        this.students = students;
        this.events = events;
        this.qr = qr;
    }

    @GetMapping("/student/{id}.png")
    public ResponseEntity<byte[]> image(@PathVariable Long id,
                                        @RequestParam(required = false) Long eventId,
                                        @RequestParam(defaultValue = QrService.MODE_ID_ONLY) String mode,
                                        @RequestParam(defaultValue = "256") int size,
                                        @RequestParam(defaultValue = "false") boolean download) {
        Student s = findStudent(id);
        Event e = findEvent(eventId);
        int px = Math.min(Math.max(size, 64), 1024);

        ResponseEntity.BodyBuilder res = ResponseEntity.ok().contentType(MediaType.IMAGE_PNG);
        if (download) {
            String file = "qr-" + QrService.sanitize(s.getStudentId()) + "-" + (e == null ? "event" : e.getId()) + ".png";
            res.header(HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment().filename(file, StandardCharsets.UTF_8).build().toString());
        } else {
            res.cacheControl(CacheControl.noCache());
        }
        return res.body(qr.png(qr.buildPayload(s, e, mode), px));
    }

    @GetMapping("/payload/{id}")
    public Map<String, String> payload(@PathVariable Long id,
                                       @RequestParam(required = false) Long eventId,
                                       @RequestParam(defaultValue = QrService.MODE_ID_ONLY) String mode) {
        return Map.of("payload", qr.buildPayload(findStudent(id), findEvent(eventId), mode));
    }

    @GetMapping("/zip")
    public ResponseEntity<byte[]> zip(@RequestParam(required = false) Long eventId,
                                      @RequestParam(defaultValue = QrService.MODE_ID_ONLY) String mode,
                                      @RequestParam(defaultValue = "") String q) {
        Event e = findEvent(eventId);
        List<Student> list = filter(q);
        if (list.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "គ្មាននិស្សិត");

        String name = "qr-" + QrService.sanitize(e == null ? "event" : e.getName()) + ".zip";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .body(qr.zip(list, e, mode));
    }

    private Student findStudent(Long id) {
        return students.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "រកមិនឃើញនិស្សិត #" + id + " ទេ។"));
    }

    /** null eventId = newest event (same default as the old page). */
    private Event findEvent(Long eventId) {
        return eventId == null ? events.findAllByOrderByIdDesc().stream().findFirst().orElse(null)
                : events.findById(eventId).orElse(null);
    }

    private List<Student> filter(String q) {
        String query = q.trim().toLowerCase();
        List<Student> all = students.findAllByOrderByNoAscIdAsc();
        if (query.isEmpty()) return all;
        return all.stream()
                .filter(s -> Stream.of(s.getNo(), s.getStudentId(), s.getName(), s.getDegree(), s.getCollege(), s.getMajor())
                        .filter(Objects::nonNull)
                        .anyMatch(v -> String.valueOf(v).toLowerCase().contains(query)))
                .toList();
    }
}
