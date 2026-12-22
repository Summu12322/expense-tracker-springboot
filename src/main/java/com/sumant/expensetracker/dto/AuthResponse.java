package com.sumant.expensetracker.dto;

public record AuthResponse(String token, Integer id, String username) {}