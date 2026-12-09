package com.dmytronik.taskmanager.service;

import com.dmytronik.taskmanager.exception.ForbiddenOperationException;
import com.dmytronik.taskmanager.exception.TaskNotFoundOrAccessException;
import com.dmytronik.taskmanager.exception.UserNotFoundException;
import com.dmytronik.taskmanager.model.Project;
import com.dmytronik.taskmanager.model.Role;
import com.dmytronik.taskmanager.model.Task;
import com.dmytronik.taskmanager.model.User;
import com.dmytronik.taskmanager.repository.TaskRepository;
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
public class TaskAccessCheckerTest {

    private static final Long TASK_ID = 1L;
    private static final Long CURRENT_USER_ID = 2L;

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectAccessChecker projectAccessChecker;
    @InjectMocks
    private TaskAccessChecker taskAccessChecker;

    @Test
    void getTaskWithEditAccess_shouldReturnTask_whenUserIsAdmin() {
        User currentUser = newCurrentUser(Role.ADMIN);

        User owner = newUser(3L);
        User reporter = newUser(4L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithEditAccess_shouldReturnTask_whenUserIsOwner() {
        User currentUser = newCurrentUser(Role.PROJECT_MANAGER);

        User reporter = newUser(4L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(currentUser);
        task.setReporter(reporter);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithEditAccess_shouldReturnTask_whenUserIsAssignee() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User reporter = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);
        task.setAssignee(currentUser);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithEditAccess_shouldReturnTask_whenUserIsReporterAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(currentUser);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithEditAccess_shouldThrowForbiddenOperation_whenUserIsReporterAndTaskIsAssigned() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User assignee = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(currentUser);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithEditAccess_shouldThrowForbiddenOperation_whenUserIsPlainMemberAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User reporter = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithEditAccess_shouldThrowTaskNotFoundOrAccess_whenUserCannotViewTask() {
        Task task = new Task();
        task.setProject(new Project());

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), CURRENT_USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(TaskNotFoundOrAccessException.class);
    }

    @Test
    void getTaskWithEditAccess_shouldThrowUserNotFound_whenUserNotFound() {
        Task task = new Task();
        task.setProject(new Project());

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), CURRENT_USER_ID)).thenReturn(true);
        when(userRepository.findById(CURRENT_USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithEditAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void getTaskWithCancellationAccess_shouldReturnTask_whenUserIsAdmin() {
        User currentUser = newCurrentUser(Role.ADMIN);

        User owner = newUser(3L);
        User reporter = newUser(4L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithCancellationAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithCancellationAccess_shouldReturnTask_whenUserIsOwner() {
        User currentUser = newCurrentUser(Role.PROJECT_MANAGER);

        User reporter = newUser(4L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(currentUser);
        task.setReporter(reporter);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithCancellationAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithCancellationAccess_shouldReturnTask_whenUserIsAssignee() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User reporter = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);
        task.setAssignee(currentUser);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithCancellationAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithCancellationAccess_shouldReturnTask_whenUserIsReporterAndTaskIsAssigned() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User assignee = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(currentUser);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithCancellationAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithCancellationAccess_shouldThrowForbiddenOperation_whenUserIsPlainMemberAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User reporter = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithCancellationAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithCancellationAccess_shouldThrowTaskNotFoundOrAccess_whenUserCannotViewTask() {
        Task task = new Task();
        task.setProject(new Project());

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), CURRENT_USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithCancellationAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(TaskNotFoundOrAccessException.class);
    }

    @Test
    void getTaskWithDeleteAccess_shouldReturnTask_whenUserIsAdmin() {
        User currentUser = newCurrentUser(Role.ADMIN);

        User owner = newUser(3L);
        User reporter = newUser(4L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithDeleteAccess_shouldReturnTask_whenUserIsOwnerAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.PROJECT_MANAGER);
        User reporter = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(currentUser);
        task.setReporter(reporter);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithDeleteAccess_shouldReturnTask_whenUserIsReporterAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(currentUser);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithDeleteAccess_shouldThrowForbiddenOperation_whenUserIsOwnerAndTaskIsAssigned() {
        User currentUser = newCurrentUser(Role.PROJECT_MANAGER);

        User reporter = newUser(4L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(currentUser);
        task.setReporter(reporter);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithDeleteAccess_shouldThrowForbiddenOperation_whenUserIsAssignee() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User reporter = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);
        task.setAssignee(currentUser);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithDeleteAccess_shouldThrowForbiddenOperation_whenUserIsReporterAndTaskIsAssigned() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User assignee = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(currentUser);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithDeleteAccess_shouldThrowForbiddenOperation_whenUserIsPlainMemberAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.USER);

        User owner = newUser(3L);
        User reporter = newUser(4L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setReporter(reporter);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithDeleteAccess_shouldThrowTaskNotFoundOrAccess_whenUserCannotViewTask() {
        Task task = new Task();
        task.setProject(new Project());

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), CURRENT_USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithDeleteAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(TaskNotFoundOrAccessException.class);
    }

    @Test
    void getTaskWithAssignAccess_shouldReturnTask_whenUserIsAdmin() {
        User currentUser = newCurrentUser(Role.ADMIN);
        User owner = newUser(3L);
        User assignee = newUser(5L);
        Long newAssigneeId = 6L;

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, newAssigneeId);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithAssignAccess_shouldReturnTask_whenUserIsOwner() {
        User currentUser = newCurrentUser(Role.PROJECT_MANAGER);
        User assignee = newUser(5L);
        Long newAssigneeId = 6L;

        Task task = newTaskWithProjectOwnedBy(currentUser);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, newAssigneeId);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithAssignAccess_shouldReturnTask_whenUserAssignsSelfAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);

        Task task = newTaskWithProjectOwnedBy(owner);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithAssignAccess_shouldThrowForbiddenOperation_whenUserAssignsSelfAndTaskIsAssigned() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, CURRENT_USER_ID))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithAssignAccess_shouldThrowForbiddenOperation_whenUserAssignsOtherAndTaskIsNotAssigned() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);
        Long newAssigneeId = 6L;

        Task task = newTaskWithProjectOwnedBy(owner);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, newAssigneeId))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithAssignAccess_shouldReturnTask_whenUserUnassignsSelf() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setAssignee(currentUser);

        stubTaskVisibleAndUserFound(currentUser, task);

        Task returnedTask = taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, null);

        assertThat(returnedTask).isSameAs(task);
    }

    @Test
    void getTaskWithAssignAccess_shouldThrowForbiddenOperation_whenUserIsNotAssigneeAndUnassigns() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);
        User assignee = newUser(5L);

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setAssignee(assignee);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, null))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithAssignAccess_shouldThrowForbiddenOperation_whenUserIsAssigneeAndAssignsOther() {
        User currentUser = newCurrentUser(Role.USER);
        User owner = newUser(3L);
        Long newAssigneeId = 6L;

        Task task = newTaskWithProjectOwnedBy(owner);
        task.setAssignee(currentUser);

        stubTaskVisibleAndUserFound(currentUser, task);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, newAssigneeId))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getTaskWithAssignAccess_shouldThrowTaskNotFoundOrAccess_whenUserCannotViewTask() {
        Task task = new Task();
        task.setProject(new Project());

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), CURRENT_USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithAssignAccess(TASK_ID, CURRENT_USER_ID, null))
                .isInstanceOf(TaskNotFoundOrAccessException.class);
    }

    @Test
    void getTaskWithViewAccess_shouldThrowTaskNotFoundOrAccess_whenTaskIsNotFound() {
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithViewAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(TaskNotFoundOrAccessException.class);
    }

    @Test
    void getTaskWithViewAccess_shouldThrowTaskNotFoundOrAccess_whenUserCannotView() {
        Task task = new Task();
        task.setProject(new Project());

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), CURRENT_USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> taskAccessChecker.getTaskWithViewAccess(TASK_ID, CURRENT_USER_ID))
                .isInstanceOf(TaskNotFoundOrAccessException.class);
    }

    @Test
    void getTaskWithViewAccess_shouldReturnTask_whenUserCanView() {
        Task task = new Task();
        task.setProject(new Project());

        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), CURRENT_USER_ID)).thenReturn(true);

        Task returnedTask = taskAccessChecker.getTaskWithViewAccess(TASK_ID, CURRENT_USER_ID);

        assertThat(returnedTask).isSameAs(task);
    }

    private void stubTaskVisibleAndUserFound(User currentUser, Task task) {
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        when(projectAccessChecker.canView(task.getProject(), currentUser.getId())).thenReturn(true);
        when(userRepository.findById(currentUser.getId())).thenReturn(Optional.of(currentUser));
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

    private Task newTaskWithProjectOwnedBy(User projectOwner) {
        Task task = new Task();
        Project project = new Project();
        project.setOwner(projectOwner);
        task.setProject(project);
        return task;
    }
}
