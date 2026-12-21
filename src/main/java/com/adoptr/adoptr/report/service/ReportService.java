package com.adoptr.adoptr.report.service;

import com.adoptr.adoptr.report.dto.request.ReportDTOin;
import com.adoptr.adoptr.report.dto.response.ReportReasonDTO;

import java.util.List;

public interface ReportService {

    List<ReportReasonDTO> reasons();

    void report(ReportDTOin request);
}
