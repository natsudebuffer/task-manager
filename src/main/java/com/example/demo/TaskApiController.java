package com.example.demo;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** タスクの REST API(JSON)。画面はこの API を fetch で呼び出す */
@RestController
@RequestMapping("/api/tasks")
public class TaskApiController {

    private static final int NAME_MAX_LENGTH = 255;

    private final TaskRepository taskRepository;

    public TaskApiController(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    /** タスク一覧(新しい順) */
    @GetMapping
    public List<TaskResponse> list() {
        return taskRepository.findAllByOrderByIdDesc().stream().map(TaskResponse::from).toList();
    }

    /** タスクを登録する。入力が不正なら 400 */
    @PostMapping
    public ResponseEntity<?> create(@RequestBody TaskRequest request) {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            return badRequest("タスク名を入力してください。");
        }
        if (name.length() > NAME_MAX_LENGTH) {
            return badRequest("タスク名は" + NAME_MAX_LENGTH + "文字以内で入力してください。");
        }
        Task task = new Task();
        task.setName(name);
        Task saved = taskRepository.save(task);
        return ResponseEntity.created(URI.create("/api/tasks/" + saved.getId())).body(TaskResponse.from(saved));
    }

    /** タスクを削除する。存在しない ID は 404 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        if (!taskRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        taskRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<Map<String, String>> badRequest(String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", message));
    }
}
