package com.uc.systemcheckin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.uc.systemcheckin.model.Event;
import com.uc.systemcheckin.model.Student;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Server-side QR generation (replaces qrcode.react + jszip in the browser). */
@Service
public class QrService {

    public static final String MODE_ID_ONLY = "id_only";
    public static final String MODE_JSON = "json_compact";

    private final ObjectMapper mapper;

    public QrService(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /** id_only = just the student id (biggest, fastest-to-scan cells); json_compact = studentId + eventId. */
    public String buildPayload(Student student, Event event, String mode) {
        String sid = student.getStudentId() == null ? "" : student.getStudentId().trim();
        if (!MODE_JSON.equals(mode)) return sid;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("studentId", sid);
        m.put("eventId", event != null && event.getId() != null ? event.getId() : "");
        try {
            return mapper.writeValueAsString(m);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] png(String text, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 4);
            BitMatrix matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("Could not generate QR code", e);
        }
    }

    public byte[] zip(List<Student> students, Event event, String mode) {
        String eventName = event != null && event.getName() != null ? event.getName() : "event";
        String folder = "qr-" + truncate(sanitize(eventName), 30) + "/";
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(bos)) {
            int i = 0;
            for (Student s : students) {
                i++;
                String safeId = sanitize(s.getStudentId());
                String safeName = truncate(sanitize(s.getName() == null ? "student" : s.getName()), 25);
                zos.putNextEntry(new ZipEntry(folder + i + "_" + safeId + "_" + safeName + ".png"));
                zos.write(png(buildPayload(s, event, mode), 512));
                zos.closeEntry();
            }
            zos.finish();
            return bos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not build ZIP", e);
        }
    }

    public static String sanitize(String s) {
        return String.valueOf(s).replaceAll("[^a-zA-Z0-9\\-_]", "_");
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
