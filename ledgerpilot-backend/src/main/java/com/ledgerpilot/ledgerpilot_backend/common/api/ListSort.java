package com.ledgerpilot.ledgerpilot_backend.common.api;

import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

/** Public sort keys are mapped explicitly; client text is never a query/property expression. */
public final class ListSort {
    private ListSort() {}
    public static PageRequest apply(PageRequest page, String requested, String fallback, Map<String,String> fields) {
        String value = requested == null || requested.isBlank() ? fallback : requested;
        String[] parts = value.split(",", -1);
        if (parts.length != 2 || !fields.containsKey(parts[0]) || !(parts[1].equals("asc") || parts[1].equals("desc")))
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_SORT","Choose a supported sort field and asc or desc direction.");
        var direction = parts[1].equals("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
        return page.withSort(Sort.by(direction, fields.get(parts[0])).and(Sort.by(direction,"id")));
    }
}
