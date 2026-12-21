package com.adoptr.adoptr.report.service.impl;

import com.adoptr.adoptr.report.dto.response.ReportReasonDTO;
import com.adoptr.adoptr.report.model.ReportTarget;
import com.adoptr.adoptr.report.repository.ReportReasonRepository;
import com.adoptr.adoptr.report.service.ReportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReportServiceImpl implements ReportService {

    private final ReportReasonRepository reasonRepository;

    public ReportServiceImpl(ReportReasonRepository reasonRepository) {
        this.reasonRepository = reasonRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportReasonDTO> reasons() {
        return reasonRepository.findByTargetOrderBySortOrderAsc(ReportTarget.PUBLICATION).stream()
                .map(reason -> new ReportReasonDTO(reason.getCode(), reason.getLabel(), reason.getDescription()))
                .toList();
    }
}
