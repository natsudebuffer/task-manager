package com.example.demo;

/** タグ追加リクエスト(POST /api/tasks/{id}/tags の JSON ボディ) */
public record TagRequest(String name) {
}
