package com.zigzag.sizz.admin.controller;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.admin.dto.*;
import com.zigzag.sizz.admin.service.AdminDashboardService;
import com.zigzag.sizz.admin.service.AdminUserService;
import com.zigzag.sizz.admin.service.AppRoleService;
import com.zigzag.sizz.admin.service.AuditLogService;
import com.zigzag.sizz.admin.service.SystemParameterService;
import com.zigzag.sizz.user.dto.UpdateRoleRequest;
import com.zigzag.sizz.user.dto.UserResponse;
import com.zigzag.sizz.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {
    private final UserService users;
    private final AdminUserService adminUserService;
    private final AppRoleService appRoleService;
    private final SystemParameterService systemParameterService;
    private final AuditLogService auditLogService;
    private final AdminDashboardService adminDashboardService;

    public AdminController(UserService users, AdminUserService adminUserService, AppRoleService appRoleService, SystemParameterService systemParameterService, AuditLogService auditLogService, AdminDashboardService adminDashboardService) {
        this.users = users;
        this.adminUserService = adminUserService;
        this.appRoleService = appRoleService;
        this.systemParameterService = systemParameterService;
        this.auditLogService = auditLogService;
        this.adminDashboardService = adminDashboardService;
    }

    // Inicio
    @GetMapping("/dashboard")
    @Operation(summary = "Resumen del inicio del administrador")
    public AdminDashboardResponse dashboard(@AuthenticationPrincipal Jwt jwt) {
        return adminDashboardService.get(UUID.fromString(jwt.getClaimAsString("uid")));
    }

    // Usuarios
    @GetMapping("/users")
    @Operation(summary = "Listar usuarios paginados", description = "Solo administradores pueden consultar los usuarios y sus roles para administrarlos.")
    public Page<UserResponse> listUsers(Pageable pageable) {
        return adminUserService.listUsers(pageable);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear un nuevo usuario con rol asignado")
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        return adminUserService.createUser(request);
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Obtener un usuario por ID")
    public UserResponse getUserById(@PathVariable UUID id) {
        return adminUserService.getUserById(id);
    }

    @PutMapping("/users/{id}")
    @Operation(summary = "Actualizar información de un usuario")
    public UserResponse updateUser(@PathVariable UUID id, @Valid @RequestBody UpdateAdminUserRequest request) {
        return adminUserService.updateUser(id, request);
    }

    @PutMapping("/users/{id}/role")
    @Operation(summary = "Asignar rol a un usuario", description = "Solo un administrador puede asignar USER, ADMIN, CASHIER o GUIDE.")
    public UserResponse updateRole(@PathVariable UUID id, @Valid @RequestBody UpdateRoleRequest request) {
        return adminUserService.updateRole(id, request.role());
    }

    // Roles
    @GetMapping("/roles")
    @Operation(summary = "Listar roles del sistema")
    public List<AppRoleResponse> listRoles() {
        return appRoleService.getAll();
    }

    @GetMapping("/roles/{code}")
    @Operation(summary = "Obtener el rol por código")
    public AppRoleResponse getRoleByCode(@PathVariable String code) {
        return appRoleService.getByCode(code);
    }

    // Parametros del sistema
    @GetMapping("/parameters")
    @Operation(summary = "Listar parámetros del sistema")
    public List<SystemParameterResponse> listParameters() {
        return systemParameterService.getAll();
    }

    @GetMapping("/parameters/{key}")
    @Operation(summary = "Obtener parámetro por clave")
    public SystemParameterResponse getParameterByKey(@PathVariable String key) {
        return systemParameterService.getByKey(key);
    }

    @PutMapping("/parameters/{key}")
    @Operation(summary = "Actualizar el valor de un parámetro")
    public SystemParameterResponse updateParameter(@PathVariable String key,
                                                   @Valid @RequestBody UpdateParameterRequest request,
                                                   @AuthenticationPrincipal Jwt jwt) {
        String email = jwt != null ? jwt.getSubject() : null;
        return systemParameterService.update(key, request, email);
    }

    // Audits
    @GetMapping("/audit")
    @Operation(summary = "Consultar bitácotra de auditoría con filtros opcionales")
    public Page<AuditLogResponse> getAuditLogs(@RequestParam(required = false) String entity,
                                               @RequestParam(required = false) UUID userId,
                                               Pageable pageable) {
        if (entity!=null && !entity.isBlank()) {
            return auditLogService.getLogsByEntity(entity, pageable);
        }
        if (userId != null) {
            return auditLogService.getLogsByUser(userId, pageable);
        }
        return auditLogService.getLogs(pageable);
    }
}
