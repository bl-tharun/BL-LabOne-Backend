
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.service.CoeLabService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AppConstants.COE_LAB_API)
public class CoeLabController {

    private final CoeLabService coeLabService;

    public CoeLabController(CoeLabService coeLabService) {
        this.coeLabService = coeLabService;
    }

    // Create CoeLab
    @PostMapping
    public ResponseEntity<CoeLabResponse> createCoeLab(
            @RequestBody CoeLabRequest request) {

        CoeLabResponse response =
                coeLabService.createCoeLab(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    // Get CoeLab By ID
    @GetMapping("/{id}")
    public ResponseEntity<CoeLabResponse> getCoeLabById(
            @PathVariable String id) {

        CoeLabResponse response =
                coeLabService.getCoeLabById(id);

        return ResponseEntity.ok(response);
    }

    // Get All CoeLabs with Search and Pagination
    @GetMapping
    public ResponseEntity<Page<CoeLabResponse>> getAllCoeLabs(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String[] sort) {

        Sort sorting = Sort.by(
                Sort.Direction.fromString(sort[1]),
                sort[0]
        );

        Pageable pageable = PageRequest.of(page, size, sorting);

        Page<CoeLabResponse> response =
                coeLabService.getAllCoeLabs(q, pageable);

        return ResponseEntity.ok(response);
    }

    // Update CoeLab
    @PutMapping("/{id}")
    public ResponseEntity<CoeLabResponse> updateCoeLab(
            @PathVariable String id,
            @RequestBody CoeLabRequest request) {

        CoeLabResponse response =
                coeLabService.updateCoeLab(id, request);

        return ResponseEntity.ok(response);
    }

    // Delete CoeLab
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCoeLab(
            @PathVariable String id) {

        coeLabService.deleteCoeLab(id);

        return ResponseEntity.noContent().build();
    }
}
