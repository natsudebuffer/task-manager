package com.example.demo;

/** ユーザーのレスポンス(パスワードは含めない) */
public record UserResponse(Long id, String loginId) {
}
