package com.example.demo;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByUserIdOrderByDueAtAsc(Long userId);

    /** 一覧用。タグも一緒に取得して、タスクごとの追加クエリ(N+1)を避ける */
    @EntityGraph(attributePaths = "tags")
    List<Task> findAllByOrderByIdDesc();

    /**
     * タスク名、またはタグ名に pattern(LIKE パターン。エスケープ文字は '!')が当てはまるタスクを新しい順に返す。
     * タグの絞り込みは exists の副問い合わせで行うので、ヒットしたタスクのタグは(検索語に当てはまらないものも)すべて取得される。
     * 大文字小文字は区別しない
     */
    @EntityGraph(attributePaths = "tags")
    @Query("""
            select t from Task t
            where lower(t.name) like lower(:pattern) escape '!'
               or exists (select 1 from t.tags g where lower(g.name) like lower(:pattern) escape '!')
            order by t.id desc
            """)
    List<Task> search(@Param("pattern") String pattern);
}
