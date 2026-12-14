package com.uc.systemcheckin.service;

import java.util.List;

/** Small immutable view models used by the templates. Use method-call syntax in Thymeleaf: ${e.name()} */
public final class Views {
    private Views() {}

    public record EventView(Long id, String name, String date, String time, String location,
                            int registered, int capacity, int pct, String status) {}

    public record StatCard(String label, String value, String change, String icon) {}

    public record AttendanceRow(Long id, String no, String studentId, String name, String gender,
                                String degree, String college, String major,
                                Long eventId, String eventName, String checkIn, String checkOut, String status) {}

    public record StatusCount(String name, int value) {}

    public record ChartSeries(List<String> labels, List<Integer> present, List<Integer> absent) {}

    public record ScanResult(boolean valid, String raw, String studentName, String studentId, String meta,
                             String eventName, String time, boolean dbSaved, String dbNote,
                             String action, String outcome, Long eventId) {}
}
