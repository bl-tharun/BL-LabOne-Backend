
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.DesignationService;

import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DesignationServiceImpl implements DesignationService {

    private final DesignationRepository designationRepository;

    public DesignationServiceImpl(DesignationRepository designationRepository) {
        this.designationRepository = designationRepository;
    }

    @Override
    public DesignationResponse getDesignationByCode(String code) {

        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Designation not found"));

        return convertToResponse(designation);
    }

    @Override
    public Page<DesignationResponse> getAllDesignations(String q, Pageable pageable) {

        Page<Designation> page = (q == null || q.isBlank())
                ? designationRepository.findAll(pageable)
                : designationRepository.findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(q.strip(), q.strip(), pageable);

        return page.map(this::convertToResponse);
    }

    @Override
    public Map<String, Short> getRanksByCode(Collection<String> codes) {
        return designationRepository.findAllById(codes).stream()
                .collect(Collectors.toMap(Designation::getCode, Designation::getRank));
    }

    private DesignationResponse convertToResponse(Designation designation) {

        return new DesignationResponse(
                designation.getCode(),
                designation.getName(),
                designation.getRank(),
                designation.getHomeView(),
                designation.getLogsTime(),
                designation.getScopeLevel(),
                designation.getPermissions()
        );
    }
}
