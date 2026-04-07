package com.zerotrust.auth.service;

import com.zerotrust.auth.dto.GroupDTO;
import com.zerotrust.auth.entity.User;
import com.zerotrust.auth.entity.UserGroup;
import com.zerotrust.auth.repository.UserGroupRepository;
import com.zerotrust.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GroupService {

    private final UserGroupRepository groupRepository;
    private final UserRepository userRepository;

    public List<UserGroup> findAll() {
        return groupRepository.findAll();
    }

    public UserGroup findById(Long id) {
        return groupRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Group not found"));
    }

    public UserGroup create(GroupDTO dto) {
        UserGroup group = new UserGroup();
        group.setName(dto.getName());
        group.setDescription(dto.getDescription());
        return groupRepository.save(group);
    }

    public UserGroup update(Long id, GroupDTO dto) {
        UserGroup group = findById(id);
        group.setName(dto.getName());
        group.setDescription(dto.getDescription());
        return groupRepository.save(group);
    }

    public void delete(Long id) {
        groupRepository.deleteById(id);
    }

    @Transactional
    public void addUserToGroup(Long userId, Long groupId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        UserGroup group = findById(groupId);
        user.getGroups().add(group);
        userRepository.save(user);
    }

    @Transactional
    public void removeUserFromGroup(Long userId, Long groupId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.getGroups().removeIf(g -> g.getId().equals(groupId));
        userRepository.save(user);
    }

    public Set<User> getUsersInGroup(Long groupId) {
        return userRepository.findAll().stream()
                .filter(u -> u.getGroups().stream().anyMatch(g -> g.getId().equals(groupId)))
                .collect(Collectors.toSet());
    }
}
