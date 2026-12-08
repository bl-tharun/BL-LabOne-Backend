
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.service.CoeLabService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(AppConstants.COE_LAB_API)
@RequiredArgsConstructor
public class CoeLabController {

    private final CoeLabService coeLabService;

    // Create CoE Lab
    @PostMapping
    public ResponseEntity<CoeLabResponse> createCoeLab(
            @Valid @RequestBody CoeLabRequest request) {

        CoeLabResponse response =
                coeLabService.createCoeLab(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    // Get CoE Lab By ID
    @GetMapping("/{id}")
    public ResponseEntity<CoeLabResponse> getCoeLabById(
            @PathVariable String id) {

        return ResponseEntity.ok(
                coeLabService.getCoeLabById(id));
    }

    // Get All CoE Labs with Search and Pagination
    @GetMapping
    public ResponseEntity<Page<CoeLabResponse>> getAllCoeLabs(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String[] sort) {

        String sortField = sort[0];
        Sort.Direction direction = Sort.Direction.ASC;

        if (sort.length > 1) {
            direction = Sort.Direction.fromString(sort[1]);
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(direction, sortField)
        );

        return ResponseEntity.ok(
                coeLabService.getAllCoeLabs(q, pageable));
    }

    // Update CoE Lab
    @PutMapping("/{id}")
    public ResponseEntity<CoeLabResponse> updateCoeLab(
            @PathVariable String id,
            @Valid @RequestBody CoeLabRequest request) {

        return ResponseEntity.ok(
                coeLabService.updateCoeLab(id, request));
    }

    // Delete CoE Lab
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCoeLab(
            @PathVariable String id) {

        coeLabService.deleteCoeLab(id);

        return ResponseEntity.noContent().build();
    }
}
