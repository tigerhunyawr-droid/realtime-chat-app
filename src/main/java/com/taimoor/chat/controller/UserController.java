package com.taimoor.chat.controller;

import com.taimoor.chat.dto.PageResponse;
import com.taimoor.chat.dto.UserRequest;
import com.taimoor.chat.dto.UserResponse;
import com.taimoor.chat.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Chat user profiles.")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a user profile.")
    public UserResponse createUser(@Valid @RequestBody UserRequest request) {
        return UserResponse.from(users.createUser(request));
    }

    @GetMapping
    @Operation(summary = "List user profiles (public).")
    public PageResponse<UserResponse> listUsers(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return PageResponse.from(users.listUsers(
                        PageRequest.of(page, size, Sort.by("username")))
                .map(UserResponse::from));
    }

    @GetMapping("/{username}")
    @Operation(summary = "Get one user profile (public).")
    public UserResponse getUser(@PathVariable("username") String username) {
        return UserResponse.from(users.getByUsername(username));
    }

    @PatchMapping("/{username}")
    @Operation(summary = "Update display name / colour of a profile.")
    public UserResponse updateUser(@PathVariable("username") String username,
                                   @Valid @RequestBody UserRequest request) {
        return UserResponse.from(users.updateUser(username, request));
    }
}
