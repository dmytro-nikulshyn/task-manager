package com.dmytronik.taskmanager.service;

import com.dmytronik.taskmanager.exception.ForbiddenOperationException;
import com.dmytronik.taskmanager.exception.ProjectNotFoundOrAccessException;
import com.dmytronik.taskmanager.exception.UserNotFoundException;
import com.dmytronik.taskmanager.model.Project;
import com.dmytronik.taskmanager.model.User;
import com.dmytronik.taskmanager.repository.ProjectRepository;
import com.dmytronik.taskmanager.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProjectAccessChecker {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    // VIEW: знайти + перевірити
    public Project getProjectWithViewAccess(Long projectId, Long currentUserId) {
        Project project = findProjectOrThrow(projectId);
        checkViewAccess(project, currentUserId);
        return project;
    }

    // VIEW: перевірити готовий (member/owner/admin)
    private void checkViewAccess(Project project, Long currentUserId) {
        if (!canView(project, currentUserId)) {
            throw new ProjectNotFoundOrAccessException(project.getId());
        }
    }

    // EDIT: знайти + перевірити
    public Project getProjectWithEditAccess(Long projectId, Long currentUserId) {
        Project project = findProjectOrThrow(projectId);
        checkEditAccess(project, currentUserId);
        return project;
    }

    // EDIT: перевірити готовий (owner/admin)
    private void checkEditAccess(Project project, Long currentUserId) {
        checkViewAccess(project, currentUserId);
        User currentUser = findUserOrThrow(currentUserId);
        if (!project.isOwner(currentUserId) && !currentUser.isAdmin()) {
            throw new ForbiddenOperationException("You do not have permission to edit this project");
        }
    }

    public boolean canView(Project project, Long userId) {
        User currentUser = findUserOrThrow(userId);
        return (project.findMember(userId).isPresent()
                || project.isOwner(userId)
                || currentUser.isAdmin());
    }

    // приватні хелпери (DRY)
    private Project findProjectOrThrow(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundOrAccessException(projectId));
    }

    private User findUserOrThrow(Long currentUserId) {
        return userRepository.findById(currentUserId)
                .orElseThrow(() -> new UserNotFoundException(currentUserId));
    }
}