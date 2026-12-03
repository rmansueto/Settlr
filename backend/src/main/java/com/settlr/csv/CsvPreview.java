package com.settlr.csv;

import java.util.List;

public record CsvPreview(List<String> headers, List<List<String>> rows, char delimiter) {}
