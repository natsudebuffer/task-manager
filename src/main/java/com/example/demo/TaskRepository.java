package com.example.demo;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByUserIdOrderByDueAtAsc(Long userId);

    /** 一覧用。タグも一緒に取得して、タスクごとの追加クエリ(N+1)を避ける */
    @EntityGraph(attributePaths = "tags")
    List<Task> findAllByOrderByIdDesc();
}
