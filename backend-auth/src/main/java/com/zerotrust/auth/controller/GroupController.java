package com.zerotrust.auth.controller;

import com.zerotrust.auth.dto.GroupDTO;
import com.zerotrust.auth.entity.UserGroup;
import com.zerotrust.auth.service.GroupService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupController {

    private final GroupService groupService;

    @GetMapping
    public ResponseEntity<List<UserGroup>> list() {
        return ResponseEntity.ok(groupService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserGroup> get(@PathVariable Long id) {
        return ResponseEntity.ok(groupService.findById(id));
    }

    @PostMapping
    public ResponseEntity<UserGroup> create(@RequestBody GroupDTO dto) {
        return ResponseEntity.ok(groupService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserGroup> update(@PathVariable Long id, @RequestBody GroupDTO dto) {
        return ResponseEntity.ok(groupService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        groupService.delete(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{groupId}/users/{userId}")
    public ResponseEntity<Void> addUser(@PathVariable Long groupId, @PathVariable Long userId) {
        groupService.addUserToGroup(userId, groupId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{groupId}/users/{userId}")
    public ResponseEntity<Void> removeUser(@PathVariable Long groupId, @PathVariable Long userId) {
        groupService.removeUserFromGroup(userId, groupId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{groupId}/users")
    public ResponseEntity<?> getUsers(@PathVariable Long groupId) {
        return ResponseEntity.ok(groupService.getUsersInGroup(groupId));
    }
}
