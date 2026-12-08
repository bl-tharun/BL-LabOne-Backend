
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.DesignationService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class DesignationServiceImpl implements DesignationService {

    private final DesignationRepository designationRepository;

    @Override
    public DesignationResponse createDesignation(DesignationRequest request) {

        if (designationRepository.existsById(request.getCode())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Designation code already exists"
            );
        }

        if (designationRepository.existsByName(request.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Designation name already exists"
            );
        }

        Designation designation = new Designation();

        designation.setCode(request.getCode());
        designation.setName(request.getName());
        designation.setRank(request.getRank());
        designation.setHomeView(request.getHomeView());
        designation.setLogsTime(request.getLogsTime());

        Designation savedDesignation =
                designationRepository.save(designation);

        return convertToResponse(savedDesignation);
    }

    @Override
    @Transactional(readOnly = true)
    public DesignationResponse getDesignationByCode(String code) {

        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Designation not found"
                ));

        return convertToResponse(designation);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DesignationResponse> getAllDesignations(
            String q,
            Pageable pageable) {

        Page<Designation> designations;

        if (q == null || q.isBlank()) {
            designations = designationRepository.findAll(pageable);
        } else {
            String search = q.trim();

            designations = designationRepository
                    .findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(
                            search,
                            search,
                            pageable
                    );
        }

        return designations.map(this::convertToResponse);
    }

    @Override
    public DesignationResponse updateDesignation(
            String code,
            DesignationRequest request) {

        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Designation not found"
                ));

        if (!designation.getName().equalsIgnoreCase(request.getName())
                && designationRepository.existsByName(request.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Designation name already exists"
            );
        }

        designation.setName(request.getName());
        designation.setRank(request.getRank());
        designation.setHomeView(request.getHomeView());
        designation.setLogsTime(request.getLogsTime());

        Designation updatedDesignation =
                designationRepository.save(designation);

        return convertToResponse(updatedDesignation);
    }

    @Override
    public void deleteDesignation(String code) {

        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Designation not found"
                ));

        designationRepository.delete(designation);
    }

    private DesignationResponse convertToResponse(
            Designation designation) {

        return new DesignationResponse(
                designation.getCode(),
                designation.getName(),
                designation.getRank(),
                designation.getHomeView(),
                designation.getLogsTime()
        );
    }
}
