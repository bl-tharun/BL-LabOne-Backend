
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DesignationService {

    DesignationResponse createDesignation(DesignationRequest request);

    DesignationResponse getDesignationByCode(String code);

    Page<DesignationResponse> getAllDesignations(
            String q,
            Pageable pageable
    );

    DesignationResponse updateDesignation(
            String code,
            DesignationRequest request
    );

    void deleteDesignation(String code);
}
