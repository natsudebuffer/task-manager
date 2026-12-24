package com.example.demo;

import java.util.Comparator;
import java.util.List;

/** タスクのレスポンス。エンティティ(User との関連を持つ)を直接 JSON にしないための DTO */
public record TaskResponse(Long id, String name, List<String> tags) {

    public static TaskResponse from(Task task) {
        List<String> tagNames = task.getTags().stream()
                .map(Tag::getName)
                .sorted(Comparator.naturalOrder())
                .toList();
        return new TaskResponse(task.getId(), task.getName(), tagNames);
    }
}
