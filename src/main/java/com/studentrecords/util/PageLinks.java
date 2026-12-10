package com.studentrecords.util;

import com.studentrecords.dto.PageResult;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pre-built pagination/export URLs so pagination controls stay declarative. */
public class PageLinks {

    private final Map<String, String> params;
    private final PageResult<?> page;

    public PageLinks(Map<String, String> params, PageResult<?> page) {
        this.params = params;
        this.page = page;
    }

    public String pageUrl(int target) {
        Map<String, String> query = new LinkedHashMap<>(params);
        query.put("page", String.valueOf(target));
        return "/students?" + TableSorter.QueryString.of(query);
    }

    public String firstUrl() {
        return pageUrl(1);
    }

    public String previousUrl() {
        return pageUrl(page.previousPage());
    }

    public String nextUrl() {
        return pageUrl(page.nextPage());
    }

    public String lastUrl() {
        return pageUrl(Math.max(1, page.totalPages()));
    }

    /** Export keeps every active filter but drops pagination. */
    public String exportUrl() {
        String query = TableSorter.QueryString.of(params);
        return "/students/export.csv" + (query.isEmpty() ? "" : "?" + query);
    }

    public String resetUrl() {
        return "/students";
    }
}
