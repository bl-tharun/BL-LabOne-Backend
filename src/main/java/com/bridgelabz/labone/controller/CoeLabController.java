package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.service.CoeLabService;
import org.springdoc.core.annotations.ParameterObject;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AppConstants.COE_LAB_API)
public class CoeLabController {

    private final CoeLabService coeLabService;

    public CoeLabController(CoeLabService coeLabService) {
        this.coeLabService = coeLabService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AppConstants.HAS_ROLE_COE_LAB_ADMIN)
    public CoeLabResponse createCoeLab(@Valid @RequestBody CoeLabRequest request) {
        return coeLabService.createCoeLab(request);
    }

    // Paged and searchable (D-39): ?q=&page=0&size=25&sort=name,asc
    @GetMapping
    public PagedModel<CoeLabResponse> getAllCoeLabs(@RequestParam(required = false) String q, @ParameterObject Pageable pageable) {
        return new PagedModel<>(coeLabService.getAllCoeLabs(q, pageable));
    }

    @GetMapping("/{id}")
    public CoeLabResponse getCoeLabById(@PathVariable String id) {
        return coeLabService.getCoeLabById(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize(AppConstants.HAS_ROLE_COE_LAB_ADMIN)
    public CoeLabResponse updateCoeLab(@PathVariable String id, @Valid @RequestBody CoeLabRequest request) {
        return coeLabService.updateCoeLab(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AppConstants.HAS_ROLE_COE_LAB_ADMIN)
    public void deleteCoeLab(@PathVariable String id) {
        coeLabService.deleteCoeLab(id);
    }
}
