
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.response.DesignationResponse;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.service.DesignationService;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DesignationServiceImpl implements DesignationService {

    private static final int MIN_RANK = 1;
    private static final int MAX_RANK = 100;
    private static final Set<String> VALID_HOME_VIEWS = Set.of(
            "executive-overview",
            "operations",
            "coe-labs",
            "lab-overview",
            "team-overview",
            "my-day",
            "my_day",
            "dashboard"
    );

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

    @Transactional(readOnly = true)
    public void validateAllDesignations() {
        List<Designation> designations = designationRepository.findAll();
        Set<String> seenCodes = new HashSet<>();
        Set<String> seenNames = new HashSet<>();
        for (Designation designation : designations) {
            validateDesignation(designation);
            String normalizedCode = designation.getCode().strip().toLowerCase(Locale.ROOT);
            String normalizedName = designation.getName().strip().toLowerCase(Locale.ROOT);
            if (!seenCodes.add(normalizedCode)) {
                throw new ConflictException("Duplicate designation code: " + designation.getCode());
            }
            if (!seenNames.add(normalizedName)) {
                throw new ConflictException("Duplicate designation name: " + designation.getName());
            }
        }
    }

    public void validateDesignation(Designation designation) {
        if (designation == null) {
            throw new BusinessRuleException("Designation must not be null");
        }
        if (designation.getCode() == null || designation.getCode().isBlank()) {
            throw new BusinessRuleException("Designation code must not be blank");
        }
        if (designation.getName() == null || designation.getName().isBlank()) {
            throw new BusinessRuleException("Designation name must not be blank");
        }
        if (designation.getRank() == null
                || designation.getRank() < MIN_RANK
                || designation.getRank() > MAX_RANK) {
            throw new BusinessRuleException("Designation rank must be between 1 and 100 inclusive");
        }
        if (designation.getHomeView() == null || !VALID_HOME_VIEWS.contains(designation.getHomeView())) {
            throw new BusinessRuleException("Invalid designation home_view: " + designation.getHomeView());
        }
        if (designation.getLogsTime() == null) {
            throw new BusinessRuleException("Designation logs_time must not be null");
        }
        if (designation.getRequiresManager() == null) {
            throw new BusinessRuleException("Designation requires_manager must not be null");
        }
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
