package com.virus.config;

import java.util.ArrayList;
import java.util.List;

/** Immutable list of configuration issues. */
public record ValidationReport(List<ValidationIssue> issues) {
	public ValidationReport {
		issues = List.copyOf(issues);
	}

	public static ValidationReport empty() {
		return new ValidationReport(List.of());
	}

	public List<ValidationIssue> errors() {
		return issues.stream().filter(issue -> issue.severity() == Severity.ERROR).toList();
	}

	public List<ValidationIssue> warnings() {
		return issues.stream().filter(issue -> issue.severity() == Severity.WARNING).toList();
	}

	public boolean hasErrors() {
		return issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR);
	}

	public ValidationReport merge(ValidationReport other) {
		List<ValidationIssue> merged = new ArrayList<>(issues);
		merged.addAll(other.issues);
		return new ValidationReport(merged);
	}
}
