
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CoeLabService {

    CoeLabResponse createCoeLab(CoeLabRequest request);

    CoeLabResponse getCoeLabById(String id);

    /**
     * Returns one page of CoE Labs.
     * Optional q matches code or name, case-insensitively.
     */
    Page<CoeLabResponse> getAllCoeLabs(
            String q,
            Pageable pageable
    );

    CoeLabResponse updateCoeLab(
            String id,
            CoeLabRequest request
    );

    void deleteCoeLab(String id);
}
