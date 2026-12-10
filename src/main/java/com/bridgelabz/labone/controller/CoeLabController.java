package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.service.CoeLabService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "CoE Labs", description = "Centre of Excellence labs")
@RestController
@RequestMapping(AppConstants.COE_LAB_API)
public class CoeLabController {

    private final CoeLabService coeLabService;

    public CoeLabController(CoeLabService coeLabService) {
        this.coeLabService = coeLabService;
    }

    @Operation(summary = "Create a CoE lab")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AppConstants.HAS_ROLE_COE_LAB_ADMIN)
    public CoeLabResponse createCoeLab(@Valid @RequestBody CoeLabRequest request) {
        return coeLabService.createCoeLab(request);
    }

    @Operation(summary = "List CoE labs with optional search and pagination")
    @GetMapping
    public PagedModel<CoeLabResponse> getAllCoeLabs(@RequestParam(required = false) String q, @ParameterObject Pageable pageable) {
        return new PagedModel<>(coeLabService.getAllCoeLabs(q, pageable));
    }

    @Operation(summary = "Get a CoE lab by ID")
    @GetMapping("/{id}")
    public CoeLabResponse getCoeLabById(@PathVariable String id) {
        return coeLabService.getCoeLabById(id);
    }

    @Operation(summary = "Update a CoE lab")
    @PutMapping("/{id}")
    @PreAuthorize(AppConstants.HAS_ROLE_COE_LAB_ADMIN)
    public CoeLabResponse updateCoeLab(@PathVariable String id, @Valid @RequestBody CoeLabRequest request) {
        return coeLabService.updateCoeLab(id, request);
    }

    @Operation(summary = "Delete a CoE lab")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AppConstants.HAS_ROLE_COE_LAB_ADMIN)
    public void deleteCoeLab(@PathVariable String id) {
        coeLabService.deleteCoeLab(id);
    }
}
