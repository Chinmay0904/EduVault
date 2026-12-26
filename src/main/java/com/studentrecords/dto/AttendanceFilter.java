package com.studentrecords.dto;

import org.springframework.web.util.UriComponentsBuilder;
import java.time.LocalDate;

public record AttendanceFilter(LocalDate date, LocalDate start, LocalDate end, String course, Integer semester,
                               String status, String q, Integer page, Integer size, String sort) {
    public AttendanceFilter {
        size = size != null && size == 50 ? 50 : 20;
        page = page == null ? 1 : Math.max(1, page);
        status = status == null ? "ACTIVE" : status;
        course = course == null ? "" : course;
        q = q == null ? "" : q.strip();
        sort = "id".equals(sort) ? "id" : "name";
    }

    public String url(String path, int target) {
        var uri = UriComponentsBuilder.fromPath(path);
        if (date != null) uri.queryParam("date", date);
        if (start != null) uri.queryParam("start", start);
        if (end != null) uri.queryParam("end", end);
        if (semester != null) uri.queryParam("semester", semester);
        return uri.queryParam("course", course).queryParam("status", status).queryParam("q", "{term}")
                .queryParam("size", size).queryParam("sort", sort).queryParam("page", target)
                .encode().buildAndExpand(q).toUriString();
    }
}
