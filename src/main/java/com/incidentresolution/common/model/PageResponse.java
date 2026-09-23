package com.incidentresolution.common.model;

import java.util.List;
import org.springframework.data.domain.Page;

/** Stable API pagination contract independent of Spring Data's internal implementation. */
public record PageResponse<T>(List<T> content,int page,int size,long totalElements,int totalPages) {
    public static <T> PageResponse<T> from(Page<T> result) {
        return new PageResponse<>(result.getContent(),result.getNumber(),result.getSize(),result.getTotalElements(),result.getTotalPages());
    }
}
