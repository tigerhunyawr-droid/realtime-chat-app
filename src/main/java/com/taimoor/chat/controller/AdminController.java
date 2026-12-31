package com.taimoor.chat.controller;

import com.taimoor.chat.dto.AdminStatsResponse;
import com.taimoor.chat.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin", description = "Admin statistics.")
public class AdminController {

    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/stats")
    @Operation(summary = "Totals, today's activity, online users, and top rooms.")
    public AdminStatsResponse stats() {
        return admin.stats();
    }
}
