
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.DesignationService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    @Transactional(readOnly = true)
    public DesignationResponse getDesignationByCode(String code) {
        Designation designation = designationRepository.findById(code)
                .orElseThrow(() -> new ResourceNotFoundException("Designation", code));
        return convertToResponse(designation);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DesignationResponse> getAllDesignations(String q, Pageable pageable) {
        Page<Designation> page = (q == null || q.isBlank())
                ? designationRepository.findAll(pageable)
                : designationRepository.findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(q.strip(), q.strip(), pageable);

        return page.map(this::convertToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Short> getRanksByCode(Collection<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Map.of();
        }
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
