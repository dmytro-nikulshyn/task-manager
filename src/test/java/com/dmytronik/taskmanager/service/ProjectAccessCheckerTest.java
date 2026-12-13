package com.dmytronik.taskmanager.service;

import com.dmytronik.taskmanager.exception.ForbiddenOperationException;
import com.dmytronik.taskmanager.exception.ProjectNotFoundOrAccessException;
import com.dmytronik.taskmanager.exception.UserNotFoundException;
import com.dmytronik.taskmanager.model.Project;
import com.dmytronik.taskmanager.model.Role;
import com.dmytronik.taskmanager.model.User;
import com.dmytronik.taskmanager.repository.ProjectRepository;
import com.dmytronik.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProjectAccessCheckerTest {

    private static final Long CURRENT_USER_ID = 1L;
    private static final Long PROJECT_ID = 2L;

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private ProjectAccessChecker projectAccessChecker;

    @Test
    void canView_shouldReturnTrue_whenUserIsPlainMember() {
        User currentUser = newCurrentUser(Role.USER);
        Project project = newProjectOwnedBy(newUser(3L));
        project.getMembers().add(currentUser);

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        boolean canView = projectAccessChecker.canView(project, CURRENT_USER_ID);

        assertThat(canView).isTrue();
    }

    @Test
    void canView_shouldReturnTrue_whenUserIsOwnerButNotMember() {
        User currentUser = newCurrentUser(Role.PROJECT_MANAGER);

        // Owner is not in members on purpose: the invariant "owner is always a member"
        // is enforced in service code, not by a database constraint, so it can be broken
        // (e.g. by direct SQL). canView keeps isOwner as a safeguard for that case.
        Project project = new Project();
        project.setOwner(currentUser);

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        boolean canView = projectAccessChecker.canView(project, CURRENT_USER_ID);

        assertThat(canView).isTrue();
    }

    @Test
    void canView_shouldReturnTrue_whenUserIsAdmin() {
        User currentUser = newCurrentUser(Role.ADMIN);
        Project project = newProjectOwnedBy(newUser(3L));

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        boolean canView = projectAccessChecker.canView(project, CURRENT_USER_ID);

        assertThat(canView).isTrue();
    }

    @Test
    void canView_shouldReturnFalse_whenUserIsNeitherMemberNorOwnerNorAdmin() {
        User currentUser = newCurrentUser(Role.USER);
        Project project = newProjectOwnedBy(newUser(3L));

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        boolean canView = projectAccessChecker.canView(project, CURRENT_USER_ID);

        assertThat(canView).isFalse();
    }

    @Test
    void canView_shouldThrowUserNotFound_whenUserNotFound() {
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessChecker.canView(new Project(), CURRENT_USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void getProjectWithViewAccess_shouldReturnProject_whenUserCanView() {
        User currentUser = newCurrentUser(Role.USER);
        Project project = newProjectOwnedBy(newUser(3L));
        project.getMembers().add(currentUser);

        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        Project returnedProject = projectAccessChecker.getProjectWithViewAccess(PROJECT_ID, CURRENT_USER_ID);

        assertThat(returnedProject).isSameAs(project);
    }

    @Test
    void getProjectWithViewAccess_shouldThrowProjectNotFoundOrAccess_whenUserCannotView() {
        User currentUser = newCurrentUser(Role.USER);
        Project project = newProjectOwnedBy(newUser(3L));

        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        assertThatThrownBy(() -> projectAccessChecker.getProjectWithViewAccess(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(ProjectNotFoundOrAccessException.class);
    }

    @Test
    void getProjectWithViewAccess_shouldThrowProjectNotFoundOrAccess_whenProjectNotFound() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessChecker.getProjectWithViewAccess(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(ProjectNotFoundOrAccessException.class);
    }

    @Test
    void getProjectWithEditAccess_shouldReturnProject_whenUserIsAdmin() {
        User currentUser = newCurrentUser(Role.ADMIN);
        Project project = newProjectOwnedBy(newUser(3L));

        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        Project returnedProject = projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID);

        assertThat(returnedProject).isSameAs(project);
    }

    @Test
    void getProjectWithEditAccess_shouldReturnProject_whenUserIsOwner() {
        User currentUser = newCurrentUser(Role.PROJECT_MANAGER);
        Project project = newProjectOwnedBy(currentUser);

        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        Project returnedProject = projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID);

        assertThat(returnedProject).isSameAs(project);
    }

    @Test
    void getProjectWithEditAccess_shouldThrowForbiddenOperation_whenUserIsPlainMember() {
        User currentUser = newCurrentUser(Role.USER);
        Project project = newProjectOwnedBy(newUser(3L));
        project.getMembers().add(currentUser);

        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        assertThatThrownBy(() -> projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getProjectWithEditAccess_shouldThrowProjectNotFoundOrAccess_whenUserCannotView() {
        User currentUser = newCurrentUser(Role.USER);
        Project project = newProjectOwnedBy(newUser(3L));

        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        assertThatThrownBy(() -> projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(ProjectNotFoundOrAccessException.class);
    }

    @Test
    void getProjectWithEditAccess_shouldThrowProjectNotFoundOrAccess_whenProjectNotFound() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(ProjectNotFoundOrAccessException.class);
    }

    private User newUser(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private User newCurrentUser(Role role) {
        User user = newUser(CURRENT_USER_ID);
        user.setRole(role);
        return user;
    }

    private Project newProjectOwnedBy(User owner) {
        Project project = new Project();
        project.setOwner(owner);
        project.getMembers().add(owner);
        return project;
    }
}
