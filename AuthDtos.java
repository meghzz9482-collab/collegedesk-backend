package com.collegedesk.controller;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(@NotBlank String identifier, @NotBlank String password, String portal) {}

    public record RegisterRequest(
            String role, String username,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank String fullName,
            String usn, String employeeCode,
            Long departmentId, Long sectionId, Integer semester, String phone) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 100) String newPassword) {}

    public record ProfileRequest(@NotBlank @Size(max = 100) String fullName, @Size(max = 30) String phone) {}

    public record ForgotRequest(@NotBlank @Email String email) {}

    public record ResetRequest(@NotBlank String token, @NotBlank @Size(min = 8, max = 100) String newPassword) {}
}
