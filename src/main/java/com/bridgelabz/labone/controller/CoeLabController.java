
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.service.CoeLabService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/coe-labs")
public class CoeLabController {

    private final CoeLabService coeLabService;

    public CoeLabController(CoeLabService coeLabService) {
        this.coeLabService = coeLabService;
    }

    @PostMapping
    public ResponseEntity<CoeLabResponse> createCoeLab(
            @RequestBody CoeLabRequest request) {

        CoeLabResponse response =
                coeLabService.createCoeLab(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CoeLabResponse> getCoeLabById(
            @PathVariable String id) {

        return ResponseEntity.ok(
                coeLabService.getCoeLabById(id));
    }

    @GetMapping
    public ResponseEntity<List<CoeLabResponse>> getAllCoeLabs() {

        return ResponseEntity.ok(
                coeLabService.getAllCoeLabs());
    }

    @PutMapping("/{id}")
    public ResponseEntity<CoeLabResponse> updateCoeLab(
            @PathVariable String id,
            @RequestBody CoeLabRequest request) {

        return ResponseEntity.ok(
                coeLabService.updateCoeLab(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCoeLab(
            @PathVariable String id) {

        coeLabService.deleteCoeLab(id);

        return ResponseEntity.noContent().build();
    }
}
