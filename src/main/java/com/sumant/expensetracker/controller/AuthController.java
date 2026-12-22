package com.sumant.expensetracker.controller;

import com.sumant.expensetracker.dto.AuthResponse;
import com.sumant.expensetracker.dto.LoginRequest;
import com.sumant.expensetracker.dto.RegisterRequest;
import com.sumant.expensetracker.dto.UserResponse;
import com.sumant.expensetracker.security.JwtService;
import com.sumant.expensetracker.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;

    public AuthController(UserService userService, JwtService jwtService) {
        this.userService = userService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        UserResponse u = userService.register(req);
        AuthResponse body = new AuthResponse(
                jwtService.generateToken(u.id(), u.username()), u.id(), u.username());
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        UserResponse u = userService.login(req);
        return new AuthResponse(jwtService.generateToken(u.id(), u.username()), u.id(), u.username());
    }
}
