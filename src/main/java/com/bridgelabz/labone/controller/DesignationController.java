package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.service.DesignationService;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.*;

// Read-only (§6, D-39): designations are reference data, changed only through migrations.
@RestController
@RequestMapping(AppConstants.DESIGNATION_API)
public class DesignationController {

    private final DesignationService designationService;

    public DesignationController(DesignationService designationService) {
        this.designationService = designationService;
    }

    // Paged and searchable (D-39): ?q=&page=0&size=25&sort=rank,desc
    @GetMapping
    public PagedModel<DesignationResponse> getAllDesignations(@RequestParam(required = false) String q,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(designationService.getAllDesignations(q, pageable));
    }

    @GetMapping("/{code}")
    public DesignationResponse getDesignationByCode(@PathVariable String code) {
        return designationService.getDesignationByCode(code);
    }
}
