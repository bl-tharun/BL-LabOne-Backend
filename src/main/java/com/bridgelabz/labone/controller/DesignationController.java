
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.service.DesignationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.DESIGNATION_API)
public class DesignationController {

    private final DesignationService designationService;

    public DesignationController(DesignationService designationService) {
        this.designationService = designationService;
    }

    // Create Designation
    @PostMapping
    public ResponseEntity<DesignationResponse> createDesignation(
            @RequestBody DesignationRequest request) {

        DesignationResponse response =
                designationService.createDesignation(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    // Get Designation By Code
    @GetMapping("/{code}")
    public ResponseEntity<DesignationResponse> getDesignationByCode(
            @PathVariable String code) {

        DesignationResponse response =
                designationService.getDesignationByCode(code);

        return ResponseEntity.ok(response);
    }

    // Get All Designations
    @GetMapping
    public ResponseEntity<List<DesignationResponse>> getAllDesignations() {

        List<DesignationResponse> response =
                designationService.getAllDesignations();

        return ResponseEntity.ok(response);
    }

    // Update Designation
    @PutMapping("/{code}")
    public ResponseEntity<DesignationResponse> updateDesignation(
            @PathVariable String code,
            @RequestBody DesignationRequest request) {

        DesignationResponse response =
                designationService.updateDesignation(code, request);

        return ResponseEntity.ok(response);
    }

    // Delete Designation
    @DeleteMapping("/{code}")
    public ResponseEntity<Void> deleteDesignation(
            @PathVariable String code) {

        designationService.deleteDesignation(code);

        return ResponseEntity.noContent().build();
    }
}
