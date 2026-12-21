package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.ProjectMemberRequest;
import com.bridgelabz.labone.dto.request.ProjectMemberUpdateRequest;
import com.bridgelabz.labone.dto.request.ProjectRequest;
import com.bridgelabz.labone.dto.response.ProjectDetailResponse;
import com.bridgelabz.labone.dto.response.ProjectMemberResponse;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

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

    /** Updates the project. A new lead who is not a member yet is added; the old lead stays a member. */
    ProjectResponse updateProject(String id, ProjectRequest request);

    /** Deletes the project and its memberships; 409 once it has tasks or logged hours. */
    void deleteProject(String id);

    ProjectMemberResponse addMember(String projectId, ProjectMemberRequest request);

    ProjectMemberResponse updateMember(String projectId, String userId, ProjectMemberUpdateRequest request);

    /** Removes a member; 422 for the lead, 409 while the member has open tasks on the project. */
    void removeMember(String projectId, String userId);
}
