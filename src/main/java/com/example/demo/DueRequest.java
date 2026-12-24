package com.example.demo;

import java.time.LocalDateTime;

/** 期日設定リクエスト(PUT /api/tasks/{id}/due の JSON ボディ)。dueAt が null なら期日を解除する */
public record DueRequest(LocalDateTime dueAt) {
}
