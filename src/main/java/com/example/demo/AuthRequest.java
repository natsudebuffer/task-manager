package com.example.demo;

/** ログイン・新規登録のリクエスト(JSON ボディ) */
public record AuthRequest(String loginId, String password) {
}
