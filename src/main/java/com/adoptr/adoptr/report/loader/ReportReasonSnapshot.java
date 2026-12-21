package com.adoptr.adoptr.report.loader;

import com.adoptr.adoptr.report.model.ReportTarget;

public record ReportReasonSnapshot(String code, ReportTarget target, String label, String description) {
}
