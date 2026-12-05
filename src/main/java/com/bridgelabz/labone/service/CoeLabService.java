
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;

import java.util.List;

public interface CoeLabService {

    CoeLabResponse createCoeLab(CoeLabRequest request);

    CoeLabResponse getCoeLabById(String id);

    List<CoeLabResponse> getAllCoeLabs();

    CoeLabResponse updateCoeLab(String id, CoeLabRequest request);

    void deleteCoeLab(String id);
}
