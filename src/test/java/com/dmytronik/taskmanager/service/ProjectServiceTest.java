package com.dmytronik.taskmanager.service;

import com.dmytronik.taskmanager.dto.ProjectCreateRequestDTO;
import com.dmytronik.taskmanager.dto.ProjectResponseDTO;
import com.dmytronik.taskmanager.dto.UserSummaryDTO;
import com.dmytronik.taskmanager.exception.ForbiddenOperationException;
import com.dmytronik.taskmanager.exception.UserNotFoundException;
import com.dmytronik.taskmanager.model.Project;
import com.dmytronik.taskmanager.model.ProjectStatus;
import com.dmytronik.taskmanager.model.Role;
import com.dmytronik.taskmanager.model.User;
import com.dmytronik.taskmanager.repository.ProjectRepository;
import com.dmytronik.taskmanager.repository.TaskRepository;
import com.dmytronik.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

    private Project newProject() {
        Project project = new Project();
        project.setId(PROJECT_ID);
        // owner is required by convertToDTO
        project.setOwner(new User());
        return project;
    }

}
