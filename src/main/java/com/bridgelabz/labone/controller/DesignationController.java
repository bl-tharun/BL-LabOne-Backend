package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.service.DesignationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.*;

// Read-only (§6, D-39): designations are reference data, changed only through migrations.
@Tag(name = "Designations", description = "Read-only reference data for job designations")
@RestController
@RequestMapping(AppConstants.DESIGNATION_API)
public class DesignationController {

    private final DesignationService designationService;

    public DesignationController(DesignationService designationService) {
        this.designationService = designationService;
    }

    @Operation(summary = "List designations with optional search and pagination")
    @GetMapping
    public PagedModel<DesignationResponse> getAllDesignations(@RequestParam(required = false) String q,
            @ParameterObject Pageable pageable) {
        return new PagedModel<>(designationService.getAllDesignations(q, pageable));
    }

    @Operation(summary = "Get a designation by code")
    @GetMapping("/{code}")
    public DesignationResponse getDesignationByCode(@PathVariable String code) {
        return designationService.getDesignationByCode(code);
    }
}
