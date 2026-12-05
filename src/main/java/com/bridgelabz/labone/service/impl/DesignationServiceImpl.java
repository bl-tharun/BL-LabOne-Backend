
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.DesignationService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;

@Service
public class DesignationServiceImpl implements DesignationService {

    private final DesignationRepository designationRepository;

    public DesignationServiceImpl(DesignationRepository designationRepository) {
        this.designationRepository = designationRepository;
    }

    @Override
    public DesignationResponse createDesignation(DesignationRequest request) {

        if (designationRepository.existsById(request.getCode())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Designation code already exists");
        }

        if (designationRepository.existsByName(request.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Designation name already exists");
        }

        Designation designation = new Designation();

        designation.setCode(request.getCode());
        designation.setName(request.getName());
        designation.setRank(request.getRank());
        designation.setHomeView(request.getHomeView());
        designation.setLogsTime(request.getLogsTime());

        Designation savedDesignation = designationRepository.save(designation);

        return convertToResponse(savedDesignation);
    }

    @Override
    public DesignationResponse getDesignationByCode(String code) {

        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Designation not found"));

        return convertToResponse(designation);
    }

    @Override
    public List<DesignationResponse> getAllDesignations() {

        return designationRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    public DesignationResponse updateDesignation(String code,
                                                 DesignationRequest request) {

        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Designation not found"));

        if (!designation.getName().equals(request.getName())
                && designationRepository.existsByName(request.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Designation name already exists");
        }

        designation.setName(request.getName());
        designation.setRank(request.getRank());
        designation.setHomeView(request.getHomeView());
        designation.setLogsTime(request.getLogsTime());

        Designation updatedDesignation = designationRepository.save(designation);

        return convertToResponse(updatedDesignation);
    }

    @Override
    @Transactional
    public void deleteDesignation(String code) {

        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Designation not found"));

        designationRepository.delete(designation);
    }

    private DesignationResponse convertToResponse(Designation designation) {

        return new DesignationResponse(
                designation.getCode(),
                designation.getName(),
                designation.getRank(),
                designation.getHomeView(),
                designation.getLogsTime()
        );
    }
}
