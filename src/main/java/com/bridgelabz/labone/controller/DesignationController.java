
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.service.DesignationService;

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
@RequestMapping(AppConstants.DESIGNATION_API)
@RequiredArgsConstructor
public class DesignationController {

    private final DesignationService designationService;

    @PostMapping
    public ResponseEntity<DesignationResponse> createDesignation(
            @Valid @RequestBody DesignationRequest request) {

        DesignationResponse response =
                designationService.createDesignation(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/{code}")
    public ResponseEntity<DesignationResponse> getDesignationByCode(
            @PathVariable String code) {

        return ResponseEntity.ok(
                designationService.getDesignationByCode(code));
    }

    @GetMapping
    public ResponseEntity<Page<DesignationResponse>> getAllDesignations(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "code,asc") String[] sort) {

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
                designationService.getAllDesignations(q, pageable));
    }

    @PutMapping("/{code}")
    public ResponseEntity<DesignationResponse> updateDesignation(
            @PathVariable String code,
            @Valid @RequestBody DesignationRequest request) {

        return ResponseEntity.ok(
                designationService.updateDesignation(code, request));
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<Void> deleteDesignation(
            @PathVariable String code) {

        designationService.deleteDesignation(code);

        return ResponseEntity.noContent().build();
    }
}
