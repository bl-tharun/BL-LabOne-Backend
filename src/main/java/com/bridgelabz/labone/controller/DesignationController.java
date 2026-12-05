
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.response.APIResponse;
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
    public ResponseEntity<APIResponse<DesignationResponse>> createDesignation(
            @RequestBody DesignationRequest request) {

        DesignationResponse response =
                designationService.createDesignation(request);

        APIResponse<DesignationResponse> apiResponse =
                APIResponse.created("Designation created successfully", response);

        return new ResponseEntity<>(apiResponse, HttpStatus.CREATED);
    }

    // Get Designation By Code
    @GetMapping("/{code}")
    public ResponseEntity<APIResponse<DesignationResponse>> getDesignationByCode(
            @PathVariable String code) {

        DesignationResponse response =
                designationService.getDesignationByCode(code);

        APIResponse<DesignationResponse> apiResponse =
                APIResponse.ok("Designation retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Get All Designations
    @GetMapping
    public ResponseEntity<APIResponse<List<DesignationResponse>>> getAllDesignations() {

        List<DesignationResponse> response =
                designationService.getAllDesignations();

        APIResponse<List<DesignationResponse>> apiResponse =
                APIResponse.ok("Designations retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Update Designation
    @PutMapping("/{code}")
    public ResponseEntity<APIResponse<DesignationResponse>> updateDesignation(
            @PathVariable String code,
            @RequestBody DesignationRequest request) {

        DesignationResponse response =
                designationService.updateDesignation(code, request);

        APIResponse<DesignationResponse> apiResponse =
                APIResponse.ok("Designation updated successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Delete Designation
    @DeleteMapping("/{code}")
    public ResponseEntity<APIResponse<Void>> deleteDesignation(
            @PathVariable String code) {

        designationService.deleteDesignation(code);

        APIResponse<Void> apiResponse =
                APIResponse.success(
                        HttpStatus.OK.value(),
                        "Designation deleted successfully"
                );

        return ResponseEntity.ok(apiResponse);
    }
}
