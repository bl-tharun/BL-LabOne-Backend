
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.service.DesignationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/designations")
public class DesignationController {

    private final DesignationService designationService;

    public DesignationController(DesignationService designationService) {
        this.designationService = designationService;
    }

    @PostMapping
    public ResponseEntity<DesignationResponse> createDesignation(
            @RequestBody DesignationRequest request) {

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
    public ResponseEntity<List<DesignationResponse>> getAllDesignations() {

        return ResponseEntity.ok(
                designationService.getAllDesignations());
    }

    @PutMapping("/{code}")
    public ResponseEntity<DesignationResponse> updateDesignation(
            @PathVariable String code,
            @RequestBody DesignationRequest request) {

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
