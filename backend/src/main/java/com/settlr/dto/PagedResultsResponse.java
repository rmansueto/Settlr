package com.settlr.dto;

import java.util.List;

public record PagedResultsResponse(
    List<MatchResultDto> items, int page, int size, long totalElements, int totalPages) {}
