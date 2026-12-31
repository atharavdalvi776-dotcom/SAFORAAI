package com.safora.api.controller;

import com.safora.api.importer.DataSourceSpec;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.importer.ImportSummary;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Authenticated endpoints for importing verified streetlight and crime-risk CSV datasets.
 */
@Validated
@RestController
@RequestMapping("/api/admin/geospatial/import")
public class GeospatialImportController {

	private final GeospatialImportService importService;

	public GeospatialImportController(GeospatialImportService importService) {
		this.importService = importService;
	}

	@PostMapping(value = "/streetlights/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ImportSummary> importStreetlightsCsv(
			@RequestParam("file") MultipartFile file,
			@RequestParam @NotBlank String sourceCode,
			@RequestParam @NotBlank String sourceName,
			@RequestParam(required = false) String license,
			@RequestParam(required = false) String sourceUrl,
			@RequestParam(defaultValue = "pune") String cityCode) throws IOException {
		if (file.isEmpty()) {
			throw new IllegalArgumentException("Uploaded CSV file must not be empty.");
		}
		DataSourceSpec spec = new DataSourceSpec(sourceCode, sourceName, license, sourceUrl, "Pune Metropolitan Region");
		ImportSummary summary = importService.importStreetlightsFromCsv(file.getInputStream(), spec, cityCode);
		return ResponseEntity.ok(summary);
	}

	@PostMapping(value = "/crime-records/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ImportSummary> importCrimeRecordsCsv(
			@RequestParam("file") MultipartFile file,
			@RequestParam @NotBlank String sourceCode,
			@RequestParam @NotBlank String sourceName,
			@RequestParam(required = false) String license,
			@RequestParam(required = false) String sourceUrl,
			@RequestParam(defaultValue = "pune") String cityCode) throws IOException {
		if (file.isEmpty()) {
			throw new IllegalArgumentException("Uploaded CSV file must not be empty.");
		}
		DataSourceSpec spec = new DataSourceSpec(sourceCode, sourceName, license, sourceUrl, "Pune Metropolitan Region");
		ImportSummary summary = importService.importCrimeRecordsFromCsv(file.getInputStream(), spec, cityCode);
		return ResponseEntity.ok(summary);
	}
}
