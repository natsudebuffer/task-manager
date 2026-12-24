package com.example.demo;

/** タスクのレスポンス。エンティティ(User・Tag との関連を持つ)を直接 JSON にしないための DTO */
public record TaskResponse(Long id, String name) {

    public static TaskResponse from(Task task) {
        return new TaskResponse(task.getId(), task.getName());
    }
}
