
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.response.APIResponse;
import com.bridgelabz.labone.service.CoeLabService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.COE_LAB_API)
public class CoeLabController {

    private final CoeLabService coeLabService;

    public CoeLabController(CoeLabService coeLabService) {
        this.coeLabService = coeLabService;
    }

    // Create CoeLab
    @PostMapping
    public ResponseEntity<APIResponse<CoeLabResponse>> createCoeLab(
            @RequestBody CoeLabRequest request) {

        CoeLabResponse response =
                coeLabService.createCoeLab(request);

        APIResponse<CoeLabResponse> apiResponse =
                APIResponse.created("CoeLab created successfully", response);

        return new ResponseEntity<>(apiResponse, HttpStatus.CREATED);
    }

    // Get CoeLab By ID
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<CoeLabResponse>> getCoeLabById(
            @PathVariable String id) {

        CoeLabResponse response =
                coeLabService.getCoeLabById(id);

        APIResponse<CoeLabResponse> apiResponse =
                APIResponse.ok("CoeLab retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Get All CoeLabs
    @GetMapping
    public ResponseEntity<APIResponse<List<CoeLabResponse>>> getAllCoeLabs() {

        List<CoeLabResponse> response =
                coeLabService.getAllCoeLabs();

        APIResponse<List<CoeLabResponse>> apiResponse =
                APIResponse.ok("CoeLabs retrieved successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Update CoeLab
    @PutMapping("/{id}")
    public ResponseEntity<APIResponse<CoeLabResponse>> updateCoeLab(
            @PathVariable String id,
            @RequestBody CoeLabRequest request) {

        CoeLabResponse response =
                coeLabService.updateCoeLab(id, request);

        APIResponse<CoeLabResponse> apiResponse =
                APIResponse.ok("CoeLab updated successfully", response);

        return ResponseEntity.ok(apiResponse);
    }

    // Delete CoeLab
    @DeleteMapping("/{id}")
    public ResponseEntity<APIResponse<Void>> deleteCoeLab(
            @PathVariable String id) {

        coeLabService.deleteCoeLab(id);

        APIResponse<Void> apiResponse =
                APIResponse.success(
                        HttpStatus.OK.value(),
                        "CoeLab deleted successfully"
                );

        return ResponseEntity.ok(apiResponse);
    }
}
