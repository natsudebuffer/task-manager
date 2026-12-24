package com.example.demo;

/** タスク登録リクエスト(POST /api/tasks の JSON ボディ) */
public record TaskRequest(String name) {
}
