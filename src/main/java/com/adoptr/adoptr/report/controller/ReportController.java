package com.adoptr.adoptr.report.controller;

import com.adoptr.adoptr.report.dto.request.ReportDTOin;
import com.adoptr.adoptr.report.dto.response.ReportReasonDTO;
import com.adoptr.adoptr.report.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/reasons")
    public List<ReportReasonDTO> reasons() {
        return reportService.reasons();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@Valid @RequestBody ReportDTOin request) {
        reportService.report(request);
    }
}
