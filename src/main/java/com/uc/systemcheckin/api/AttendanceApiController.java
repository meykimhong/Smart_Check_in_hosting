package com.uc.systemcheckin.api;

import com.uc.systemcheckin.service.AttendanceService;
import com.uc.systemcheckin.service.CheckInService;
import com.uc.systemcheckin.service.CsvService;
import com.uc.systemcheckin.service.Views.AttendanceRow;
import com.uc.systemcheckin.service.Views.ScanResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * REST API for attendance (HTTP Basic).
 *
 *   GET  /api/attendance?q=&status=ALL&eventId=   list rows (check-in + check-out times); eventId = one event only
 *   GET  /api/attendance/counts?eventId=          Present / Late / Absent totals (optionally for one event)
 *   POST /api/attendance/check-in                 {"student_id":"66-220171","event_id":3}
 *   POST /api/attendance/check-out                {"student_id":"66-220171","event_id":3}
 *
 * Attendance is per event: the same student can check in / out of each event once.
 * Status codes: 200 saved / already done, 404 student or event not found,
 * 409 check-out before check-in for that event (or QR belongs to another event), 500 database error.
 * The body is always the scan result.
 */
@RestController
@RequestMapping("/api/attendance")
public class AttendanceApiController {

    private final AttendanceService attendance;
    private final CheckInService checkIn;
    private final CsvService csv;

    public AttendanceApiController(AttendanceService attendance, CheckInService checkIn, CsvService csv) {
        this.attendance = attendance;
        this.checkIn = checkIn;
        this.csv = csv;
    }

    /** {Present, Late, Absent} totals over ALL rows (the summary cards on the attendance page). */
    @GetMapping("/counts")
    public Map<String, Integer> counts(@RequestParam(required = false) Long eventId) {
        return attendance.counts(attendance.forEvent(attendance.allRows(), eventId));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "") String q,
                                         @RequestParam(defaultValue = "ALL") String status,
                                         @RequestParam(required = false) Long eventId) {
        List<AttendanceRow> rows = attendance.filter(attendance.forEvent(attendance.allRows(), eventId), q, status);
        return csv.csv("របាយការណ៍វត្តមាន-" + LocalDate.now(),
                List.of("ល.រ", "អត្តលេខ", "ឈ្មោះ", "ភេទ", "កម្រិតសញ្ញាបត្រ", "មហាវិទ្យាល័យ", "ជំនាញ", "ឈ្មោះព្រឹត្តិការណ៍", "ម៉ោងចូល", "ម៉ោងចេញ", "ស្ថានភាព"),
                rows.stream().map(r -> List.<Object>of(r.no(), r.studentId(), r.name(), r.gender(), r.degree(),
                        r.college(), r.major(), r.eventName(), r.checkIn(), r.checkOut(), r.status())).toList());
    }

    @GetMapping
    public List<AttendanceRow> list(@RequestParam(defaultValue = "") String q,
                                    @RequestParam(defaultValue = "ALL") String status,
                                    @RequestParam(required = false) Long eventId) {
        return attendance.filter(attendance.forEvent(attendance.allRows(), eventId), q, status);
    }

    @PostMapping("/check-in")
    public ResponseEntity<ScanResult> checkIn(@Valid @RequestBody AttendanceActionRequest req) {
        return respond(checkIn.checkIn(req.studentId(), req.eventId()));
    }

    @PostMapping("/check-out")
    public ResponseEntity<ScanResult> checkOut(@Valid @RequestBody AttendanceActionRequest req) {
        return respond(checkIn.checkOut(req.studentId(), req.eventId()));
    }

    private ResponseEntity<ScanResult> respond(ScanResult r) {
        HttpStatus status = switch (r.outcome()) {
            case CheckInService.NOT_FOUND, CheckInService.EVENT_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CheckInService.NOT_CHECKED_IN, CheckInService.WRONG_EVENT -> HttpStatus.CONFLICT;
            case CheckInService.ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.OK;
        };
        return ResponseEntity.status(status).body(r);
    }
}
