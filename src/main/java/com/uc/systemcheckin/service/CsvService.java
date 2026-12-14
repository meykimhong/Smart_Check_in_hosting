package com.uc.systemcheckin.service;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Port of utils/exportCsv.js: UTF-8 with BOM (Khmer + Excel friendly), quoted cells, CRLF lines. */
@Service
public class CsvService {

    public ResponseEntity<byte[]> csv(String filename, List<String> headers, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", headers.stream().map(this::cell).toList()));
        for (List<Object> row : rows) {
            sb.append("\r\n").append(String.join(",", row.stream().map(this::cell).toList()));
        }
        byte[] body = ("﻿" + sb).getBytes(StandardCharsets.UTF_8);
        String safeName = filename.replaceAll("(?i)\\.csv$", "") + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(safeName, StandardCharsets.UTF_8).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    private String cell(Object value) {
        if (value == null) return "\"\"";
        String s = String.valueOf(value)
                .replaceAll("\\r?\\n|\\r", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
