package com.safora.api.importer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight RFC-4180-compatible CSV line parser supporting quoted fields.
 */
final class CsvLineParser {

	private CsvLineParser() {
	}

	static List<String> parseLine(String line) {
		List<String> fields = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		boolean inQuotes = false;

		for (int i = 0; i < line.length(); i++) {
			char ch = line.charAt(i);
			if (ch == '"') {
				if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
					current.append('"');
					i++;
				} else {
					inQuotes = !inQuotes;
				}
			} else if (ch == ',' && !inQuotes) {
				fields.add(current.toString().trim());
				current.setLength(0);
			} else {
				current.append(ch);
			}
		}
		fields.add(current.toString().trim());
		return fields;
	}

	static Map<String, Integer> indexHeader(String headerLine) {
		List<String> headers = parseLine(headerLine);
		Map<String, Integer> index = new HashMap<>();
		for (int i = 0; i < headers.size(); i++) {
			index.put(headers.get(i).toLowerCase(), i);
		}
		return index;
	}

	static String getField(List<String> row, Map<String, Integer> headerIndex, String columnName) {
		Integer idx = headerIndex.get(columnName.toLowerCase());
		if (idx == null || idx >= row.size()) {
			return null;
		}
		String value = row.get(idx);
		return value == null || value.isBlank() ? null : value.trim();
	}
}
