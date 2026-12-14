package com.uc.systemcheckin.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Port of parseQrPayload() from QRScanner.jsx: JSON, vCard or plain text (student id). */
public final class QrPayloadParser {

    public record Parsed(String studentId, String eventId, String name, String eventName) {}

    private static final Pattern VCARD = Pattern.compile("BEGIN:VCARD", Pattern.CASE_INSENSITIVE);
    private static final Pattern FN = Pattern.compile("^FN(?:;[^:\\r\\n]*)?:([^\\r\\n]+)",
            Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
    private static final Pattern TAGGED = Pattern.compile(
            "(?:STUDENT[_-]?ID|X-STUDENT-ID|UID|EMPLOYEEID|ID)[:=]\\s*([^\\r\\n;]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOKEN_SPLIT = Pattern.compile("[\\r\\n;:,|\\s]+");

    private QrPayloadParser() {}

    public static Parsed parse(String rawText, Set<String> knownStudentIds, ObjectMapper mapper) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty()) return new Parsed("", null, "", "");

        // 1. JSON
        try {
            JsonNode node = mapper.readTree(text);
            if (node != null && node.isObject()) {
                String sid = firstText(node, "studentId", "student_id", "id");
                String eventId = firstText(node, "eventId", "event_id");
                return new Parsed(
                        sid == null ? "" : sid.trim(),
                        eventId == null || eventId.isBlank() ? null : eventId.trim(),
                        nz(firstText(node, "name", "fullName")).trim(),
                        nz(firstText(node, "eventName", "event_name")).trim());
            }
        } catch (Exception ignored) {
            // not JSON
        }

        // 2. vCard
        if (VCARD.matcher(text).find()) {
            Matcher fn = FN.matcher(text);
            String vName = fn.find() ? fn.group(1).trim() : "";

            Matcher tagged = TAGGED.matcher(text);
            if (tagged.find() && !tagged.group(1).isBlank()) {
                return new Parsed(tagged.group(1).trim(), null, vName, "");
            }
            for (String token : TOKEN_SPLIT.split(text)) {
                String t = token.trim();
                if (!t.isEmpty() && knownStudentIds.contains(t)) {
                    return new Parsed(t, null, vName, "");
                }
            }
            return new Parsed("", null, vName, "");
        }

        // 3. plain text, e.g. 66-220171
        return new Parsed(text, null, "", "");
    }

    private static String firstText(JsonNode node, String... keys) {
        for (String k : keys) {
            JsonNode v = node.get(k);
            if (v != null && !v.isNull()) return v.asText();
        }
        return null;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
