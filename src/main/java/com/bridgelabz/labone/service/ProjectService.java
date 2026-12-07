package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.ProjectRequest;
import com.bridgelabz.labone.dto.response.ProjectResponse;

import java.util.List;

public interface ProjectService {

    ProjectResponse createProject(ProjectRequest request);

    ProjectResponse getProjectById(String id);

    List<ProjectResponse> getAllProjects();

    ProjectResponse updateProject(String id, ProjectRequest request);

    void deleteProject(String id);
}