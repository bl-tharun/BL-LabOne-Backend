
package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.AppUserRequest;
import com.bridgelabz.labone.dto.request.UserSkillRequest;
import com.bridgelabz.labone.dto.response.AppUserResponse;
import com.bridgelabz.labone.dto.response.UserSkillResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.Designation;
import com.bridgelabz.labone.entity.Skill;
import com.bridgelabz.labone.entity.UserSkill;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.DesignationRepository;
import com.bridgelabz.labone.repository.SkillRepository;
import com.bridgelabz.labone.repository.UserSkillRepository;
import com.bridgelabz.labone.service.AppUserService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AppUserServiceImpl implements AppUserService {

    private final AppUserRepository appUserRepository;
    private final DesignationRepository designationRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;

    public AppUserServiceImpl(AppUserRepository appUserRepository,
                              DesignationRepository designationRepository,
                              SkillRepository skillRepository,
                              UserSkillRepository userSkillRepository) {
        this.appUserRepository = appUserRepository;
        this.designationRepository = designationRepository;
        this.skillRepository = skillRepository;
        this.userSkillRepository = userSkillRepository;
    }

    @Override
    @Transactional
    public AppUserResponse createAppUser(AppUserRequest request) {
        if (appUserRepository.existsByEmail(request.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }

        AppUser appUser = new AppUser();
        mapRequestToEntity(request, appUser);

        if (request.getManagerId() != null) {
            validateManager(request.getManagerId(), appUser.getDesignationCode(), null);
        }

        return convertToResponse(appUserRepository.save(appUser));
    }

    @Override
    public Page<AppUserResponse> getAllAppUsers(String q, String locationId, String coeLabId,
                                               String designationCode, String status, String skill,
                                               Pageable pageable) {
        String qParam = (q == null || q.isBlank()) ? null : q.strip();
        String locationParam = (locationId == null || locationId.isBlank()) ? null : locationId;
        String coeParam = (coeLabId == null || coeLabId.isBlank()) ? null : coeLabId;
        String desgParam = (designationCode == null || designationCode.isBlank()) ? null : designationCode;
        String statusParam = (status == null || status.isBlank()) ? null : status;
        String skillParam = (skill == null || skill.isBlank()) ? null : skill;

        Page<AppUser> page = (skillParam != null)
                ? appUserRepository.findWithFiltersAndSkill(qParam, locationParam, coeParam, desgParam, statusParam, skillParam, pageable)
                : appUserRepository.findWithFilters(qParam, locationParam, coeParam, desgParam, statusParam, pageable);

        return page.map(this::convertToResponse);
    }

    @Override
    public AppUserResponse getAppUserById(String id) {
        return convertToResponse(findOrThrow(id));
    }

    @Override
    @Transactional
    public AppUserResponse updateAppUser(String id, AppUserRequest request) {
        AppUser appUser = findOrThrow(id);

        if (appUserRepository.existsByEmailAndIdNot(request.getEmail(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }

        mapRequestToEntity(request, appUser);

        if (request.getManagerId() != null) {
            validateManager(request.getManagerId(), appUser.getDesignationCode(), id);
        }

        return convertToResponse(appUserRepository.save(appUser));
    }

    @Override
    @Transactional
    public AppUserResponse updateStatus(String id, String status) {
        AppUser appUser = findOrThrow(id);

        if ("INACTIVE".equals(status)) {
            if (appUserRepository.existsByManagerIdAndStatus(id, "ACTIVE")) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot deactivate: user has active direct reports");
            }
        }

        appUser.setStatus(status);
        return convertToResponse(appUserRepository.save(appUser));
    }

    @Override
    @Transactional
    public AppUserResponse updateSkills(String id, List<UserSkillRequest> skills) {
        AppUser appUser = findOrThrow(id);

        userSkillRepository.deleteByUserId(id);

        List<UserSkill> newSkills = new ArrayList<>();
        for (UserSkillRequest req : skills) {
            Skill skill = skillRepository.findByNameIgnoreCase(req.getSkillName())
                    .orElseGet(() -> skillRepository.save(new Skill(req.getSkillName())));
            newSkills.add(new UserSkill(id, skill.getId(), req.getLevel()));
        }
        userSkillRepository.saveAll(newSkills);

        return convertToResponse(appUser);
    }

    @Override
    @Transactional
    public void deleteAppUser(String id) {
        AppUser appUser = findOrThrow(id);

        List<AppUser> directReports = appUserRepository.findByManagerId(id);
        if (!directReports.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete: user has direct reports");
        }

        userSkillRepository.deleteByUserId(id);
        appUserRepository.delete(appUser);
    }

    private AppUser findOrThrow(String id) {
        return appUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found: " + id));
    }

    private void mapRequestToEntity(AppUserRequest request, AppUser appUser) {
        appUser.setEmail(request.getEmail());
        appUser.setFullName(request.getFullName());
        appUser.setDesignationCode(request.getDesignationCode());
        appUser.setLocationId(request.getLocationId());
        appUser.setCoeLabId(request.getCoeLabId());
        appUser.setBaseCode(request.getBaseCode());
        appUser.setManagerId(request.getManagerId());
        appUser.setQualification(request.getQualification());
        appUser.setBranch(request.getBranch());
        appUser.setTotalExpMonths(request.getTotalExpMonths());
        appUser.setBlExpMonths(request.getBlExpMonths());
        appUser.setJoinedOn(request.getJoinedOn());
        if (request.getCapacityHours() != null) {
            appUser.setCapacityHours(request.getCapacityHours());
        }
    }

    private void validateManager(String managerId, String userDesignationCode, String userId) {
        AppUser manager = appUserRepository.findById(managerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Manager not found: " + managerId));

        if (!"ACTIVE".equals(manager.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Manager must be ACTIVE");
        }

        Designation userDesig = designationRepository.findById(userDesignationCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Designation not found: " + userDesignationCode));

        Designation managerDesig = designationRepository.findById(manager.getDesignationCode())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Manager designation not found"));

        if (managerDesig.getRank() <= userDesig.getRank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Manager must have a higher rank than the user");
        }

        if (userId != null) {
            checkNoReportingLoop(userId, managerId);
        }
    }

    private void checkNoReportingLoop(String userId, String proposedManagerId) {
        Set<String> visited = new HashSet<>();
        String current = proposedManagerId;
        while (current != null) {
            if (current.equals(userId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Manager assignment would create a reporting loop");
            }
            if (!visited.add(current)) {
                break;
            }
            AppUser node = appUserRepository.findById(current).orElse(null);
            current = (node != null) ? node.getManagerId() : null;
        }
    }

    private AppUserResponse convertToResponse(AppUser appUser) {
        AppUserResponse response = new AppUserResponse();
        response.setId(appUser.getId());
        response.setEmail(appUser.getEmail());
        response.setFullName(appUser.getFullName());
        response.setDesignationCode(appUser.getDesignationCode());
        response.setLocationId(appUser.getLocationId());
        response.setCoeLabId(appUser.getCoeLabId());
        response.setBaseCode(appUser.getBaseCode());
        response.setManagerId(appUser.getManagerId());
        response.setQualification(appUser.getQualification());
        response.setBranch(appUser.getBranch());
        response.setTotalExpMonths(appUser.getTotalExpMonths());
        response.setBlExpMonths(appUser.getBlExpMonths());
        response.setJoinedOn(appUser.getJoinedOn());
        response.setCapacityHours(appUser.getCapacityHours());
        response.setStatus(appUser.getStatus());
        response.setCreatedAt(appUser.getCreatedAt());
        response.setUpdatedAt(appUser.getUpdatedAt());

        List<UserSkill> userSkills = userSkillRepository.findByUserId(appUser.getId());
        List<UserSkillResponse> skillResponses = new ArrayList<>();
        for (UserSkill us : userSkills) {
            skillRepository.findById(us.getSkillId()).ifPresent(skill -> {
                UserSkillResponse sr = new UserSkillResponse();
                sr.setSkillId(skill.getId());
                sr.setSkillName(skill.getName());
                sr.setLevel(us.getLevel());
                skillResponses.add(sr);
            });
        }
        response.setSkills(skillResponses);

        return response;
    }
}
