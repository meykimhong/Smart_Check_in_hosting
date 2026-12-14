package com.uc.systemcheckin.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.uc.systemcheckin.model.Attendance;
import com.uc.systemcheckin.model.Event;
import com.uc.systemcheckin.model.Student;
import com.uc.systemcheckin.repository.AttendanceRepository;
import com.uc.systemcheckin.repository.EventRepository;
import com.uc.systemcheckin.repository.RegistrationRepository;
import com.uc.systemcheckin.repository.StudentRepository;
import com.uc.systemcheckin.service.QrPayloadParser.Parsed;
import com.uc.systemcheckin.service.Views.ScanResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Server side of QRScanner.jsx: decode payload -> find student -> find event -> record check-in / check-out.
 *
 * Attendance is tracked PER EVENT: a student can check in once and check out once for every event
 * (even several events on the same day). Check-out requires a check-in for the same event first.
 *
 * Which event is used (first match wins):
 *   1. the explicit eventId sent by the scanner page (the event the operator selected)
 *   2. the eventId inside the QR payload (json_compact mode)
 *   3. the only "Ongoing" event, else the newest event (legacy fallback)
 * If 1 and 2 are both present and differ, the scan is rejected (WRONG_EVENT).
 */
@Service
public class CheckInService {

    public static final String CHECK_IN = "Check-in";
    public static final String CHECK_OUT = "Check-out";

    /** Machine-readable result of a scan (ScanResult.outcome). */
    public static final String SAVED = "SAVED";
    public static final String ALREADY = "ALREADY";
    public static final String NOT_CHECKED_IN = "NOT_CHECKED_IN";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String EVENT_NOT_FOUND = "EVENT_NOT_FOUND";
    public static final String WRONG_EVENT = "WRONG_EVENT";
    public static final String ERROR = "ERROR";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final StudentRepository students;
    private final EventRepository events;
    private final AttendanceRepository attendance;
    private final RegistrationRepository registrations;
    private final ObjectMapper mapper;
    private final ZoneId zone;

    public CheckInService(StudentRepository students, EventRepository events, AttendanceRepository attendance,
                          RegistrationRepository registrations, ObjectMapper mapper,
                          @Value("${app.timezone:Asia/Phnom_Penh}") String tz) {
        this.students = students;
        this.events = events;
        this.attendance = attendance;
        this.registrations = registrations;
        this.mapper = mapper;
        this.zone = ZoneId.of(tz);
    }

    /** Check a student in (kept for existing callers). */
    public ScanResult process(String rawText) {
        return process(rawText, CHECK_IN, null);
    }

    public ScanResult process(String rawText, String action) {
        return process(rawText, action, null);
    }

    public ScanResult checkIn(String rawText) {
        return process(rawText, CHECK_IN, null);
    }

    public ScanResult checkOut(String rawText) {
        return process(rawText, CHECK_OUT, null);
    }

    public ScanResult checkIn(String rawText, Long eventId) {
        return process(rawText, CHECK_IN, eventId);
    }

    public ScanResult checkOut(String rawText, Long eventId) {
        return process(rawText, CHECK_OUT, eventId);
    }

    /**
     * @param action  "check-out" (any case, "out" also accepted) for check-out; anything else means check-in.
     * @param eventId event chosen by the operator; null = take it from the QR code / fall back (see class doc).
     */
    public ScanResult process(String rawText, String action, Long eventId) {
        boolean out = isCheckOut(action);
        String actionLabel = out ? CHECK_OUT : CHECK_IN;
        String text = rawText == null ? "" : rawText.trim();
        String time = TIME.format(Instant.now().atZone(zone));

        // Known ids are only needed for the vCard token search, so load lazily.
        Parsed parsed = QrPayloadParser.parse(text, lazyKnownIds(text), mapper);
        String scannedId = parsed.studentId();

        // ---- which event? -------------------------------------------------------------------
        Long qrEventId = parseLong(parsed.eventId());
        if (eventId != null && qrEventId != null && !eventId.equals(qrEventId)) {
            return new ScanResult(false, text, parsed.name().isEmpty() ? "និស្សិតមិនស្គាល់" : parsed.name(),
                    scannedId.isEmpty() ? "—" : scannedId,
                    "QR នេះសម្រាប់ព្រឹត្តិការណ៍ #" + qrEventId + " មិនមែន #" + eventId + " ទេ",
                    "", time, false, "", actionLabel, WRONG_EVENT, eventId);
        }
        Long wanted = eventId != null ? eventId : qrEventId;
        Optional<Event> eventOpt = wanted != null ? events.findById(wanted) : defaultEvent();
        if (eventOpt.isEmpty()) {
            return new ScanResult(false, text, parsed.name().isEmpty() ? "និស្សិតមិនស្គាល់" : parsed.name(),
                    scannedId.isEmpty() ? "—" : scannedId,
                    wanted != null ? "រកមិនឃើញព្រឹត្តិការណ៍ #" + wanted : "មិនទាន់មានព្រឹត្តិការណ៍ទេ",
                    "", time, false, "", actionLabel, EVENT_NOT_FOUND, wanted);
        }
        Event event = eventOpt.get();
        String eventName = event.getName() == null || event.getName().isBlank()
                ? "ព្រឹត្តិការណ៍ #" + event.getId() : event.getName();

        // ---- which student? -----------------------------------------------------------------
        Optional<Student> matched = scannedId.isEmpty() ? Optional.empty() : students.findByStudentId(scannedId);
        if (matched.isEmpty()) {
            return new ScanResult(false, text,
                    parsed.name().isEmpty() ? "និស្សិតមិនស្គាល់" : parsed.name(),
                    scannedId.isEmpty() ? "—" : scannedId,
                    "រកមិនឃើញក្នុងបញ្ជីនិស្សិត", eventName, time, false, "", actionLabel, NOT_FOUND, event.getId());
        }

        Student s = matched.get();
        String[] r = out ? doCheckOut(s, event) : doCheckIn(s, event, eventName);   // {outcome, note}
        String outcome = r[0];
        boolean saved = SAVED.equals(outcome) || ALREADY.equals(outcome);

        String meta = String.join(" • ", nz(s.getDegree()), nz(s.getCollege()), nz(s.getMajor()));
        return new ScanResult(true, text, s.getName(), s.getStudentId(), meta, eventName, time,
                saved, r[1], actionLabel, outcome, event.getId());
    }

    private String[] doCheckIn(Student s, Event event, String eventName) {
        try {
            if (attendance.findByStudentIdAndEventId(s.getStudentId(), event.getId()).isPresent()) {
                return new String[]{ALREADY, "បានកត់ត្រាចូលក្នុងព្រឹត្តិការណ៍នេះរួចហើយ"};
            }
            Attendance a = new Attendance();
            a.setStudentId(s.getStudentId());
            a.setEventId(event.getId());
            a.setAttendanceDate(LocalDate.now(zone));
            a.setCheckIn(Instant.now());
            a.setStatus(Attendance.PRESENT);
            a.setEventName(eventName);
            a.setStudentName(s.getName());
            attendance.save(a);
            markRegistrationCheckedIn(s, event);
            return new String[]{SAVED, "បានរក្សាទុកក្នុងវត្តមាន"};
        } catch (DataIntegrityViolationException dup) {
            // two scans raced; the unique (student, event) constraint kept only one row
            return new String[]{ALREADY, "បានកត់ត្រាចូលក្នុងព្រឹត្តិការណ៍នេះរួចហើយ"};
        } catch (RuntimeException ex) {
            return new String[]{ERROR, ex.getMessage() == null ? "រក្សាទុកការកត់ត្រាចូលបរាជ័យ" : ex.getMessage()};
        }
    }

    private String[] doCheckOut(Student s, Event event) {
        try {
            Optional<Attendance> row = attendance.findByStudentIdAndEventId(s.getStudentId(), event.getId());
            if (row.isEmpty()) {
                return new String[]{NOT_CHECKED_IN, "មិនទាន់កត់ត្រាចូលក្នុងព្រឹត្តិការណ៍នេះទេ — សូមកត់ត្រាចូលជាមុនសិន"};
            }
            Attendance a = row.get();
            if (a.getCheckOut() != null) {
                return new String[]{ALREADY, "បានកត់ត្រាចេញពីព្រឹត្តិការណ៍នេះរួចហើយ"};
            }
            a.setCheckOut(Instant.now());
            attendance.save(a);
            return new String[]{SAVED, "បានរក្សាទុកការកត់ត្រាចេញក្នុងវត្តមាន"};
        } catch (RuntimeException ex) {
            return new String[]{ERROR, ex.getMessage() == null ? "រក្សាទុកការកត់ត្រាចេញបរាជ័យ" : ex.getMessage()};
        }
    }

    /** Keeps the Supabase-style "register" row in sync (only if the student registered for this event). */
    private void markRegistrationCheckedIn(Student s, Event event) {
        try {
            registrations.findFirstByEventIdAndStudentId(event.getId(), s.getStudentId()).ifPresent(reg -> {
                if (!reg.isCheckedIn()) {
                    reg.setCheckedIn(true);
                    registrations.save(reg);
                }
            });
        } catch (RuntimeException ignored) {
            // attendance is already saved; the register flag is a nice-to-have
        }
    }

    /** No event chosen anywhere: the only Ongoing event, otherwise the newest one. */
    private Optional<Event> defaultEvent() {
        List<Event> all = events.findAllByOrderByIdDesc();
        List<Event> ongoing = all.stream().filter(e -> Event.ONGOING.equals(e.getStatus())).toList();
        if (ongoing.size() == 1) return Optional.of(ongoing.get(0));
        return all.stream().findFirst();
    }

    private static Long parseLong(String v) {
        if (v == null || v.isBlank()) return null;
        try {
            return Long.valueOf(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isCheckOut(String action) {
        if (action == null) return false;
        String a = action.trim().toLowerCase().replace("_", "-");
        return a.equals("check-out") || a.equals("checkout") || a.equals("out");
    }

    private Set<String> lazyKnownIds(String text) {
        if (!text.toUpperCase().contains("BEGIN:VCARD")) return Set.of();
        Set<String> ids = new HashSet<>();
        students.findAll().forEach(s -> {
            if (s.getStudentId() != null) ids.add(s.getStudentId().trim());
        });
        return ids;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
