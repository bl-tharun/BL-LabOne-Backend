
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.DesignationRequest;
import com.bridgelabz.labone.dto.response.DesignationResponse;

import java.util.List;

public interface DesignationService {

    DesignationResponse createDesignation(DesignationRequest request);

    DesignationResponse getDesignationByCode(String code);

    List<DesignationResponse> getAllDesignations();

    DesignationResponse updateDesignation(String code, DesignationRequest request);

    void deleteDesignation(String code);
}
