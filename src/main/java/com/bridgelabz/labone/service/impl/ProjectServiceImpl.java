package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.ProjectRequest;
import com.bridgelabz.labone.dto.response.ProjectResponse;
import com.bridgelabz.labone.entity.Project;
import com.bridgelabz.labone.repository.ProjectRepository;
import com.bridgelabz.labone.service.ProjectService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;

    public ProjectServiceImpl(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    @Override
    public ProjectResponse createProject(ProjectRequest request) {

        validateDates(request);

        if (projectRepository.existsByName(request.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Project name already exists"
            );
        }

        Project project = new Project();

        project.setName(request.getName());
        project.setType(
                request.getType() == null || request.getType().isBlank()
                        ? "INTERNAL"
                        : request.getType()
        );
        project.setCoeLabId(request.getCoeLabId());
        project.setLeadId(request.getLeadId());
        project.setStatus(
                request.getStatus() == null || request.getStatus().isBlank()
                        ? "PLANNING"
                        : request.getStatus()
        );
        project.setStartDate(request.getStartDate());
        project.setEndDate(request.getEndDate());

        Project savedProject = projectRepository.save(project);

        return convertToResponse(savedProject);
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(String id) {

        Project project = findProjectById(id);

        return convertToResponse(project);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects() {

        return projectRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Override
    public ProjectResponse updateProject(String id, ProjectRequest request) {

        validateDates(request);

        Project project = findProjectById(id);

        if (projectRepository.existsByNameAndIdNot(request.getName(), id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Project name already exists"
            );
        }

        project.setName(request.getName());

        project.setType(
                request.getType() == null || request.getType().isBlank()
                        ? "INTERNAL"
                        : request.getType()
        );

        project.setCoeLabId(request.getCoeLabId());
        project.setLeadId(request.getLeadId());

        project.setStatus(
                request.getStatus() == null || request.getStatus().isBlank()
                        ? "PLANNING"
                        : request.getStatus()
        );

        project.setStartDate(request.getStartDate());
        project.setEndDate(request.getEndDate());

        Project updatedProject = projectRepository.save(project);

        return convertToResponse(updatedProject);
    }

    @Override
    public void deleteProject(String id) {

        Project project = findProjectById(id);

        projectRepository.delete(project);
    }

    private Project findProjectById(String id) {

        return projectRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found with ID: " + id
                ));
    }

    private void validateDates(ProjectRequest request) {

        if (request.getEndDate() != null
                && request.getStartDate() != null
                && request.getEndDate().isBefore(request.getStartDate())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End date cannot be before start date"
            );
        }
    }

    private ProjectResponse convertToResponse(Project project) {

        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getType(),
                project.getCoeLabId(),
                project.getLeadId(),
                project.getStatus(),
                project.getStartDate(),
                project.getEndDate()
        );
    }
}