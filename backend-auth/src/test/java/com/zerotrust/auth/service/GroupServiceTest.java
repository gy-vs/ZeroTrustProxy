package com.zerotrust.auth.service;

import com.zerotrust.auth.dto.GroupDTO;
import com.zerotrust.auth.entity.User;
import com.zerotrust.auth.entity.UserGroup;
import com.zerotrust.auth.repository.UserGroupRepository;
import com.zerotrust.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupServiceTest {

    @Mock
    private UserGroupRepository groupRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private GroupService groupService;

    @Test
    void testCreate_Success() {
        GroupDTO dto = new GroupDTO();
        dto.setName("new-group");
        dto.setDescription("New Group");

        when(groupRepository.save(any(UserGroup.class))).thenAnswer(i -> {
            UserGroup g = i.getArgument(0);
            g.setId(1L);
            return g;
        });

        UserGroup result = groupService.create(dto);

        assertNotNull(result);
        assertEquals("new-group", result.getName());
        verify(groupRepository).save(any(UserGroup.class));
    }

    @Test
    void testFindAll() {
        List<UserGroup> groups = Arrays.asList(
            createGroup(1L, "admins"),
            createGroup(2L, "users")
        );

        when(groupRepository.findAll()).thenReturn(groups);

        List<UserGroup> result = groupService.findAll();

        assertEquals(2, result.size());
        assertEquals("admins", result.get(0).getName());
    }

    @Test
    void testFindById_Success() {
        UserGroup group = createGroup(1L, "admins");
        when(groupRepository.findById(1L)).thenReturn(Optional.of(group));

        UserGroup result = groupService.findById(1L);

        assertEquals("admins", result.getName());
    }

    @Test
    void testFindById_NotFound() {
        when(groupRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> groupService.findById(1L));
    }

    @Test
    void testAddUserToGroup_Success() {
        User user = new User();
        user.setId(1L);
        user.setGroups(new HashSet<>());

        UserGroup group = createGroup(1L, "admins");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(groupRepository.findById(1L)).thenReturn(Optional.of(group));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        groupService.addUserToGroup(1L, 1L);

        assertTrue(user.getGroups().contains(group));
        verify(userRepository).save(user);
    }

    @Test
    void testRemoveUserFromGroup() {
        UserGroup group = createGroup(1L, "admins");
        
        User user = new User();
        user.setId(1L);
        user.setGroups(new HashSet<>(Collections.singleton(group)));

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        groupService.removeUserFromGroup(1L, 1L);

        assertFalse(user.getGroups().contains(group));
        verify(userRepository).save(user);
    }

    @Test
    void testDelete() {
        doNothing().when(groupRepository).deleteById(1L);

        groupService.delete(1L);

        verify(groupRepository).deleteById(1L);
    }

    private UserGroup createGroup(Long id, String name) {
        UserGroup group = new UserGroup();
        group.setId(id);
        group.setName(name);
        return group;
    }
}
