package com.example.demo;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/** タスクのレスポンス。エンティティ(User との関連を持つ)を直接 JSON にしないための DTO */
public record TaskResponse(Long id, String name, LocalDateTime dueAt, List<TagResponse> tags) {

    public static TaskResponse from(Task task) {
        List<TagResponse> tags = task.getTags().stream()
                .map(TagResponse::from)
                .sorted(Comparator.comparing(TagResponse::name))
                .toList();
        return new TaskResponse(task.getId(), task.getName(), task.getDueAt(), tags);
    }
}
