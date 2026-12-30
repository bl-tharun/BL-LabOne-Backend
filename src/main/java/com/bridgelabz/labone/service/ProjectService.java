package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.ProjectMemberRequest;
import com.bridgelabz.labone.dto.request.ProjectMemberUpdateRequest;
import com.bridgelabz.labone.dto.request.ProjectRequest;
import com.bridgelabz.labone.dto.request.ProjectUpdateRequest;
import com.bridgelabz.labone.dto.response.ProjectAccess;
import com.bridgelabz.labone.dto.response.ProjectDetailResponse;
import com.bridgelabz.labone.dto.response.ProjectMemberResponse;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * Projects and their members (PRJ-01 to PRJ-04). A project the caller can't see is a 404; changing one they can see
 * but not manage is a 403.
 */
public interface ProjectService {

    /** Creates the project and adds its lead as a member. */
    ProjectResponse createProject(ProjectRequest request);

    /** One page of the projects the caller can see; q (optional) matches project, CoE lab, lead or member name. */
    Page<ProjectResponse> getAllProjects(String q, String coeLabId, String status, Pageable pageable);

    /** The project with its KPIs and the team's hours this week. */
    ProjectDetailResponse getProjectById(String id);

    /** The project if the caller can see it, empty otherwise; for modules that work inside a project. */
    Optional<ProjectAccess> findVisibleProject(String id);

    /**
     * Checks that the user can work on the project (in the caller's scope, active, CoE Lab Head or below) and adds them
     * at 4 hours a week if they aren't a member (TSK-05). The caller must have checked access to the project: unlike
     * {@link #addMember} this doesn't need the permission to manage projects, which Module Leads don't have.
     */
    void addAssignee(String projectId, String userId);

    /** Names by project id, for display; no scope check. */
    Map<String, String> getProjectNames(Collection<String> ids);

    /**
     * Updates the project; 409 if it changed since the version sent. A new lead gets the lead role, and is added if not
     * a member yet; the old lead stays a member with a normal role.
     */
    ProjectResponse updateProject(String id, ProjectUpdateRequest request);

    /** Deletes the project and its memberships; 409 once it has tasks or logged hours. */
    void deleteProject(String id);

    ProjectMemberResponse addMember(String projectId, ProjectMemberRequest request);

    ProjectMemberResponse updateMember(String projectId, String userId, ProjectMemberUpdateRequest request);

    /** Removes a member; 422 for the lead, 409 while the member has open tasks on the project. */
    void removeMember(String projectId, String userId);
}
