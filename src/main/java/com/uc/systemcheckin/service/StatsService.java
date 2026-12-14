package com.uc.systemcheckin.service;

import com.uc.systemcheckin.model.Attendance;
import com.uc.systemcheckin.model.Event;
import com.uc.systemcheckin.model.Registration;
import com.uc.systemcheckin.repository.AttendanceRepository;
import com.uc.systemcheckin.repository.EventRepository;
import com.uc.systemcheckin.repository.RegistrationRepository;
import com.uc.systemcheckin.repository.StudentRepository;
import com.uc.systemcheckin.service.Views.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Port of the calculations done in Dashboard.jsx, Events.jsx and Reports.jsx. */
@Service
@Transactional(readOnly = true)
public class StatsService {

    private static final Set<String> VALID_EVENT_STATUSES = Set.of("Upcoming", "Completed", "Ongoing");

    private final StudentRepository students;
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final AttendanceRepository attendance;
    private final ZoneId zone;

    public StatsService(StudentRepository students, EventRepository events, RegistrationRepository registrations,
                        AttendanceRepository attendance, @Value("${app.timezone:Asia/Phnom_Penh}") String tz) {
        this.students = students;
        this.events = events;
        this.registrations = registrations;
        this.attendance = attendance;
        this.zone = ZoneId.of(tz);
    }

    // ------------------------------------------------------------------ events

    /**
     * @param zeroMeansMissing Dashboard treats registered==0 as "not set" (JS: Number(x) || fallback);
     *                         the Events/Reports pages only treat null as "not set".
     */
    public List<EventView> eventViews(boolean zeroMeansMissing) {
        List<Event> evts = events.findAllByOrderByIdDesc();
        List<Registration> regs = registrations.findAll();
        long studentsCount = students.count();

        List<EventView> out = new ArrayList<>();
        for (Event ev : evts) {
            long regForEvent = regs.stream().filter(r -> ev.getId().equals(r.getEventId())).count();
            Integer stored = ev.getRegistered();

            int registered;
            if (stored != null && !(zeroMeansMissing && stored == 0)) registered = stored;
            else if (regForEvent > 0) registered = (int) regForEvent;
            else registered = (int) studentsCount;

            int capacity = Math.max(Math.max(ev.getCapacity() == null || ev.getCapacity() == 0 ? 100 : ev.getCapacity(),
                    registered), 1);
            int pct = Math.min(100, (int) Math.round(registered * 100.0 / capacity));

            String status = ev.getStatus() != null && VALID_EVENT_STATUSES.contains(ev.getStatus())
                    ? ev.getStatus() : "Upcoming";

            out.add(new EventView(ev.getId(),
                    ev.getName() == null || ev.getName().isBlank() ? "ពិធីប្រគល់សញ្ញាបត្រ #" + ev.getId() : ev.getName(),
                    ev.getDate() == null ? "មិនទាន់កំណត់" : ev.getDate().toString(),
                    ev.getTime() == null || ev.getTime().isBlank() ? "08:00 AM" : ev.getTime(),
                    ev.getLocation() == null || ev.getLocation().isBlank() ? "សាលធំ UC" : ev.getLocation(),
                    registered, capacity, pct, status));
        }
        return out;
    }

    // --------------------------------------------------------------- dashboard

    public List<StatCard> dashboardStats() {
        long totalStudents = students.count();
        List<Event> evts = events.findAll();
        List<Registration> regs = registrations.findAll();
        long attendanceCount = attendance.count();

        long presentFromReg = regs.stream().filter(Registration::isCheckedIn).count();
        long totalPresent = Math.max(presentFromReg, attendanceCount);
        long baseTotal = Math.max(Math.max(totalStudents, regs.size()), 1);
        long rate = Math.min(100, Math.round(totalPresent * 100.0 / baseTotal));
        long active = evts.stream().filter(e -> e.getStatus() == null || "Upcoming".equals(e.getStatus())).count();

        return List.of(
                new StatCard("និស្សិតសរុប", fmt(totalStudents),
                        Math.max(1, (long) Math.ceil(totalStudents / 40.0)) + " តុ", "users"),
                new StatCard("ព្រឹត្តិការណ៍សរុប", fmt(evts.size()), active + " កំពុងសកម្ម", "calendar"),
                new StatCard("វត្តមានដែលបានកត់ត្រាចូល", fmt(totalPresent), "អត្រា " + rate + "%", "check"),
                new StatCard("ការចុះឈ្មោះ", fmt(regs.isEmpty() ? totalStudents : regs.size()),
                        "មូលដ្ឋានទិន្នន័យផ្ទាល់", "chart"));
    }

    public List<EventView> upcomingEvents() {
        return eventViews(true).stream()
                .filter(e -> e.status().equals("Upcoming") || e.status().equals("Ongoing"))
                .limit(4)
                .toList();
    }

    /** Present vs absent percentage for the last 6 months (Dashboard bar chart). */
    public ChartSeries dashboardTrend() {
        List<Attendance> rows = attendance.findAll();
        long totalBase = Math.max(Math.max(students.count(), registrations.count()), 1);
        List<YearMonth> months = lastSixMonths();

        List<String> labels = new ArrayList<>();
        List<Integer> present = new ArrayList<>();
        List<Integer> absent = new ArrayList<>();
        for (YearMonth ym : months) {
            long count = rows.stream().filter(r -> ym.equals(monthOf(r))).count();
            long basis = count > 0 ? count : rows.size();
            int pct = (int) Math.min(100, Math.round(basis * 100.0 / totalBase));
            labels.add(khMonth(ym));
            present.add(pct);
            absent.add(Math.max(0, 100 - pct));
        }
        return new ChartSeries(labels, present, absent);
    }

    // ----------------------------------------------------------------- reports

    public List<StatusCount> statusBreakdown() {
        int present = 0, late = 0, absent = 0;
        for (Attendance a : attendance.findAll()) {
            String st = a.getStatus() == null ? "Present" : a.getStatus();
            switch (st) {
                case "Late" -> late++;
                case "Absent" -> absent++;
                default -> present++; // unknown statuses count as Present (same as the React code)
            }
        }
        return List.of(new StatusCount("Present", present), new StatusCount("Late", late),
                new StatusCount("Absent", absent));
    }

    /** Monthly attendance rate (non-absent) for the last 6 months (Reports line chart). */
    public ChartSeries reportsTrend() {
        List<Attendance> rows = attendance.findAll();
        long baseTotal = Math.max(Math.max(students.count(), registrations.count()), 1);
        long nonAbsentTotal = rows.stream().filter(r -> !"Absent".equals(r.getStatus())).count();

        List<String> labels = new ArrayList<>();
        List<Integer> present = new ArrayList<>();
        for (YearMonth ym : lastSixMonths()) {
            long count = rows.stream()
                    .filter(r -> ym.equals(monthOf(r)) && !"Absent".equals(r.getStatus()))
                    .count();
            long active = count > 0 ? count : nonAbsentTotal;
            present.add((int) Math.min(100, Math.round(active * 100.0 / baseTotal)));
            labels.add(khMonth(ym));
        }
        return new ChartSeries(labels, present, List.of());
    }

    public long attendanceCount() {
        return attendance.count();
    }

    // ----------------------------------------------------------------- helpers

    private List<YearMonth> lastSixMonths() {
        YearMonth now = YearMonth.now(zone);
        List<YearMonth> list = new ArrayList<>();
        for (int i = 5; i >= 0; i--) list.add(now.minusMonths(i));
        return list;
    }

    private YearMonth monthOf(Attendance a) {
        Instant ci = a.getCheckIn();
        if (ci != null) return YearMonth.from(ci.atZone(zone));
        LocalDate d = a.getAttendanceDate();
        return d == null ? null : YearMonth.from(d);
    }

    private static final String[] KH_MONTHS = {"មករា", "កុម្ភៈ", "មីនា", "មេសា", "ឧសភា", "មិថុនា",
            "កក្កដា", "សីហា", "កញ្ញា", "តុលា", "វិច្ឆិកា", "ធ្នូ"};

    private static String khMonth(YearMonth ym) {
        return KH_MONTHS[ym.getMonthValue() - 1];
    }

    private static String fmt(long n) {
        return String.format(Locale.US, "%,d", n);
    }
}
