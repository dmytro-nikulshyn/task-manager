package com.dmytronik.taskmanager.service;

import com.dmytronik.taskmanager.dto.ProjectCreateRequestDTO;
import com.dmytronik.taskmanager.dto.ProjectResponseDTO;
import com.dmytronik.taskmanager.dto.UserSummaryDTO;
import com.dmytronik.taskmanager.exception.ForbiddenOperationException;
import com.dmytronik.taskmanager.exception.MemberHasTasksException;
import com.dmytronik.taskmanager.exception.MemberNotFoundException;
import com.dmytronik.taskmanager.exception.NotProjectMemberException;
import com.dmytronik.taskmanager.exception.UserNotFoundException;
import com.dmytronik.taskmanager.model.Project;
import com.dmytronik.taskmanager.model.ProjectStatus;
import com.dmytronik.taskmanager.model.Role;
import com.dmytronik.taskmanager.model.TaskStatus;
import com.dmytronik.taskmanager.model.User;
import com.dmytronik.taskmanager.repository.ProjectRepository;
import com.dmytronik.taskmanager.repository.TaskRepository;
import com.dmytronik.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProjectServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long CURRENT_USER_ID = 2L;

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private ProjectAccessChecker projectAccessChecker;
    @InjectMocks
    private ProjectService projectService;

    @Test
    void createProject_shouldReturnDTO_whenProjectCreated() {
        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);

        ProjectCreateRequestDTO projectCreateRequestDTO = new ProjectCreateRequestDTO();
        projectCreateRequestDTO.setTitle("Project 1");
        projectCreateRequestDTO.setDescription("Project 1 description");

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocationOnMock -> {
            Project savedProject = invocationOnMock.getArgument(0);
            savedProject.setId(PROJECT_ID);
            return savedProject;
        });

        ProjectResponseDTO projectResponseDTO = projectService.createProject(projectCreateRequestDTO, CURRENT_USER_ID);

        assertThat(projectResponseDTO.getId()).isEqualTo(PROJECT_ID);
        assertThat(projectResponseDTO.getTitle()).isEqualTo("Project 1");
        assertThat(projectResponseDTO.getDescription()).isEqualTo("Project 1 description");
        assertThat(projectResponseDTO.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
        assertThat(projectResponseDTO.getOwner().getId()).isEqualTo(CURRENT_USER_ID);
        assertThat(projectResponseDTO.getMembers()).extracting(UserSummaryDTO::getId).containsExactly(CURRENT_USER_ID);
    }

    @Test
    void createProject_shouldThrowUserNotFound_whenUserNotFound() {
        ProjectCreateRequestDTO projectCreateRequestDTO = new ProjectCreateRequestDTO();

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.createProject(projectCreateRequestDTO, CURRENT_USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void getProjectsByOwnerId_shouldReturnListOfDTOs_whenUserIsOwnerButNotAdmin() {
        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);
        currentUser.setRole(Role.PROJECT_MANAGER);

        Project project = newProject();
        project.setOwner(currentUser);

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));
        when(projectRepository.findByOwnerId(CURRENT_USER_ID)).thenReturn(List.of(project));

        List<ProjectResponseDTO> projectResponseDTOs = projectService.getProjectsByOwnerId(
                CURRENT_USER_ID, CURRENT_USER_ID);

        assertThat(projectResponseDTOs).hasSize(1);
        assertThat(projectResponseDTOs.get(0).getId()).isEqualTo(PROJECT_ID);
        assertThat(projectResponseDTOs.get(0).getOwner().getId()).isEqualTo(CURRENT_USER_ID);
    }

    @Test
    void getProjectsByOwnerId_shouldReturnListOfDTOs_whenUserIsAdminButNotOwner() {
        Long ownerId = 3L;

        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);
        currentUser.setRole(Role.ADMIN);

        User owner = new User();
        owner.setId(ownerId);
        Project project = newProject();
        project.setOwner(owner);

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));
        when(projectRepository.findByOwnerId(ownerId)).thenReturn(List.of(project));

        List<ProjectResponseDTO> projectResponseDTOs = projectService.getProjectsByOwnerId(ownerId, CURRENT_USER_ID);

        assertThat(projectResponseDTOs).hasSize(1);
        assertThat(projectResponseDTOs.get(0).getId()).isEqualTo(PROJECT_ID);
        assertThat(projectResponseDTOs.get(0).getOwner().getId()).isEqualTo(ownerId);
    }

    @Test
    void getProjectsByOwnerId_shouldThrowForbiddenOperation_whenUserIsNeitherAdminNorOwner() {
        Long ownerId = 3L;

        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);
        currentUser.setRole(Role.PROJECT_MANAGER);

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));

        assertThatThrownBy(() -> projectService.getProjectsByOwnerId(ownerId, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getProjectsByOwnerId_shouldThrowUserNotFound_whenUserNotFound() {
        Long ownerId = 3L;

        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.getProjectsByOwnerId(ownerId, CURRENT_USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void removeMember_shouldRemoveMember_whenMemberIsNotOwnerAndHasNoActiveTasks() {
        Long memberId = 3L;

        User member = new User();
        member.setId(memberId);
        member.setUsername("userName");
        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);
        currentUser.setUsername("currentUserName");

        Project project = newProject();
        project.setOwner(currentUser);
        project.getMembers().addAll(List.of(member, currentUser));

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);
        when(taskRepository.existsByProjectIdAndAssigneeIdAndStatusIn(PROJECT_ID, memberId, TaskStatus.ACTIVE))
                .thenReturn(false);
        when(projectRepository.save(project)).thenReturn(project);

        ProjectResponseDTO projectResponseDTO = projectService.removeMember(PROJECT_ID, memberId, CURRENT_USER_ID);

        assertThat(projectResponseDTO.getMembers()).extracting(UserSummaryDTO::getId).containsExactly(CURRENT_USER_ID);
    }

    @Test
    void removeMember_shouldThrowForbiddenOperation_whenUserCannotEditProject() {
        Long memberId = 3L;

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .thenThrow(new ForbiddenOperationException("Removing member access denied"));

        assertThatThrownBy(() -> projectService.removeMember(PROJECT_ID, memberId, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void removeMember_shouldThrowForbiddenOperation_whenMemberIsOwner() {
        User owner = new User();
        Long ownerId = 3L;
        owner.setId(ownerId);

        Project project = newProject();
        project.setOwner(owner);
        project.getMembers().add(owner);

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);

        assertThatThrownBy(() -> projectService.removeMember(PROJECT_ID, ownerId, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void removeMember_shouldThrowNotProjectMember_whenUserIsNotProjectMember() {
        Long memberId = 3L;

        Project project = newProject();
        project.getOwner().setId(CURRENT_USER_ID);
        project.getMembers().add(project.getOwner());

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);

        assertThatThrownBy(() -> projectService.removeMember(PROJECT_ID, memberId, CURRENT_USER_ID))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    void removeMember_shouldThrowMemberHasTasks_whenMemberHasActiveTasks() {
        User member = new User();
        Long memberId = 3L;
        member.setId(memberId);

        Project project = newProject();
        project.getOwner().setId(CURRENT_USER_ID);
        project.getMembers().add(project.getOwner());
        project.getMembers().add(member);

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);
        when(taskRepository.existsByProjectIdAndAssigneeIdAndStatusIn(PROJECT_ID, memberId, TaskStatus.ACTIVE))
                .thenReturn(true);

        assertThatThrownBy(() -> projectService.removeMember(PROJECT_ID, memberId, CURRENT_USER_ID))
                .isInstanceOf(MemberHasTasksException.class);
    }

    @Test
    void deleteProject_shouldDeleteProject_whenUserIsOwnerButNotAdminAndProjectHasNoTasks() {
        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);
        currentUser.setRole(Role.PROJECT_MANAGER);

        Project project = newProject();
        project.setOwner(currentUser);

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));
        when(taskRepository.existsByProjectId(PROJECT_ID)).thenReturn(false);

        projectService.deleteProject(PROJECT_ID, CURRENT_USER_ID);

        InOrder inOrder = inOrder(taskRepository, projectRepository);
        inOrder.verify(taskRepository).deleteAllByProjectId(PROJECT_ID);
        inOrder.verify(projectRepository).delete(project);
    }

    @Test
    void deleteProject_shouldDeleteProject_whenUserIsAdminAndOwnerAndProjectHasTasks() {
        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);
        currentUser.setRole(Role.ADMIN);

        Project project = newProject();
        project.setOwner(currentUser);

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));
        // Project has tasks. For an admin, && short-circuits and this stub is never called,
        // hence lenient(). The stub is still needed: if the admin check is replaced with
        // an isOwner check, this method gets called, returns true and the test fails.
        lenient().when(taskRepository.existsByProjectId(PROJECT_ID)).thenReturn(true);

        projectService.deleteProject(PROJECT_ID, CURRENT_USER_ID);

        InOrder inOrder = inOrder(taskRepository, projectRepository);
        inOrder.verify(taskRepository).deleteAllByProjectId(PROJECT_ID);
        inOrder.verify(projectRepository).delete(project);
    }

    @Test
    void deleteProject_shouldThrowForbiddenOperation_whenUserCannotEditProject() {
        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .thenThrow(new ForbiddenOperationException("Delete access denied"));

        assertThatThrownBy(() -> projectService.deleteProject(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void deleteProject_shouldThrowForbiddenOperation_whenUserIsOwnerButNotAdminAndProjectHasTasks() {
        User currentUser = new User();
        currentUser.setId(CURRENT_USER_ID);
        currentUser.setRole(Role.PROJECT_MANAGER);

        Project project = newProject();
        project.setOwner(currentUser);

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .thenReturn(project);
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.of(currentUser));
        when(taskRepository.existsByProjectId(PROJECT_ID)).thenReturn(true);

        assertThatThrownBy(() -> projectService.deleteProject(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void deleteProject_shouldThrowUserNotFound_whenUserNotFound() {
        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(new Project());
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.deleteProject(PROJECT_ID, CURRENT_USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void addMember_shouldAddMember_whenUserToAddExists() {
        User newMember = new User();
        Long newMemberId = 3L;
        newMember.setId(newMemberId);
        newMember.setUsername("newMemberName");

        Project project = newProject();
        User owner = project.getOwner();
        owner.setId(CURRENT_USER_ID);
        owner.setUsername("ownerName");
        project.getMembers().add(owner);

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);
        when(userRepository.findById(newMemberId)).thenReturn(Optional.of(newMember));
        when(projectRepository.save(project)).thenReturn(project);

        ProjectResponseDTO projectResponseDTO = projectService.addMember(PROJECT_ID, newMemberId, CURRENT_USER_ID);

        assertThat(projectResponseDTO.getMembers()).extracting(UserSummaryDTO::getId)
                .containsExactlyInAnyOrder(CURRENT_USER_ID, newMemberId);
    }

    @Test
    void addMember_shouldThrowForbiddenOperation_whenUserCannotEditProject() {
        Long newMemberId = 3L;

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .thenThrow(new ForbiddenOperationException("Adding members access denied"));

        assertThatThrownBy(() -> projectService.addMember(PROJECT_ID, newMemberId, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void addMember_shouldThrowMemberNotFound_whenUserToAddNotFound() {
        Long newMemberId = 3L;

        when(projectAccessChecker.getProjectWithEditAccess(PROJECT_ID, CURRENT_USER_ID))
                .thenReturn(new Project());
        when(userRepository.findById(newMemberId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.addMember(PROJECT_ID, newMemberId, CURRENT_USER_ID))
                .isInstanceOf(MemberNotFoundException.class);
    }

    @Test
    void getProjectById_shouldReturnMembersSortedByUsername_whenMembersAreUnsorted() {
        Project project = newProject();
        User alpha = project.getOwner();
        alpha.setId(CURRENT_USER_ID);
        alpha.setUsername("alpha");

        User bravo = new User();
        bravo.setId(3L);
        bravo.setUsername("bravo");

        User charlie = new User();
        charlie.setId(4L);
        charlie.setUsername("charlie");

        project.setMembers(new LinkedHashSet<>(List.of(charlie, bravo, alpha)));

        when(projectAccessChecker.getProjectWithViewAccess(PROJECT_ID, CURRENT_USER_ID)).thenReturn(project);

        ProjectResponseDTO projectResponseDTO = projectService.getProjectById(PROJECT_ID, CURRENT_USER_ID);

        assertThat(projectResponseDTO.getMembers()).extracting(UserSummaryDTO::getUsername)
                .containsExactly("alpha", "bravo", "charlie");
    }

    private Project newProject() {
        Project project = new Project();
        project.setId(PROJECT_ID);
        // owner is required by convertToDTO
        project.setOwner(new User());
        return project;
    }

}
