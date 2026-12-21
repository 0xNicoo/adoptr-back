package com.adoptr.adoptr.report.error;

import com.adoptr.adoptr.shared.exception.error.ErrorCode;

public enum ReportError implements ErrorCode {
    OWN_PUBLICATION("REPORT_OWN_PUBLICATION", "REPORT", "No podés reportar tus propias publicaciones"),
    NOT_REPORTABLE("REPORT_NOT_REPORTABLE", "REPORT", "Solo se pueden reportar publicaciones en adopción"),
    REASON_NOT_FOUND("REPORT_REASON_NOT_FOUND", "REPORT", "El motivo del reporte no existe"),
    ALREADY_EXISTS("REPORT_ALREADY_EXISTS", "REPORT", "Ya reportaste esta publicación"),
    NOT_FOUND("REPORT_NOT_FOUND", "REPORT", "No se encontró el reporte"),
    NOT_PENDING("REPORT_NOT_PENDING", "REPORT", "El reporte ya fue cerrado");

    private final String code;
    private final String model;
    private final String message;

    ReportError(String code, String model, String message) {
        this.code = code;
        this.model = model;
        this.message = message;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public String getModel() {
        return model;
    }
}
