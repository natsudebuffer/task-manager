package com.example.demo;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** タスクの REST API(JSON)。画面はこの API を fetch で呼び出す */
@RestController
@RequestMapping("/api/tasks")
public class TaskApiController {

    private static final int NAME_MAX_LENGTH = 255;
    private static final int TAG_NAME_MAX_LENGTH = 50;

    private final TaskRepository taskRepository;
    private final TagRepository tagRepository;

    public TaskApiController(TaskRepository taskRepository, TagRepository tagRepository) {
        this.taskRepository = taskRepository;
        this.tagRepository = tagRepository;
    }

    /**
     * タスク一覧(新しい順)。
     * q を指定すると、タスク名またはタグ名に q を含むタスクだけに絞り込む(前後の空白は無視、空なら全件)
     */
    @GetMapping
    public List<TaskResponse> list(@RequestParam(name = "q", required = false) String q) {
        String keyword = q == null ? "" : q.strip();
        List<Task> tasks = keyword.isEmpty()
                ? taskRepository.findAllByOrderByIdDesc()
                : taskRepository.search("%" + escapeLike(keyword) + "%");
        return tasks.stream().map(TaskResponse::from).toList();
    }

    /** LIKE の特殊文字(% _)と、エスケープ文字(!)を、文字そのものとして扱えるようにする */
    private static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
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

    /**
     * タスクの期日を設定する。dueAt が null なら期日を解除する。
     * 日時の形式が不正(存在しない日付を含む)なら 400、タスクがなければ 404
     */
    @PutMapping("/{id}/due")
    @Transactional
    public ResponseEntity<?> setDue(@PathVariable("id") Long id, @RequestBody DueRequest request) {
        Task task = taskRepository.findById(id).orElse(null);
        if (task == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "タスクが見つかりません。"));
        }
        task.setDueAt(request == null ? null : request.dueAt());
        return ResponseEntity.ok(TaskResponse.from(task));
    }

    /**
     * タスクにタグを追加する。同じ名前のタグがあればそれを使い、なければ新しく作る。
     * すでに付いているタグを指定しても何も変わらない(200)。タスクがなければ 404、入力が不正なら 400
     */
    @PostMapping("/{id}/tags")
    @Transactional
    public ResponseEntity<?> addTag(@PathVariable("id") Long id, @RequestBody TagRequest request) {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            return badRequest("タグを入力してください。");
        }
        if (name.length() > TAG_NAME_MAX_LENGTH) {
            return badRequest("タグは" + TAG_NAME_MAX_LENGTH + "文字以内で入力してください。");
        }
        Task task = taskRepository.findById(id).orElse(null);
        if (task == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "タスクが見つかりません。"));
        }
        Tag tag = tagRepository.findByName(name).orElseGet(() -> {
            Tag created = new Tag();
            created.setName(name);
            return tagRepository.save(created);
        });
        task.getTags().add(tag);
        return ResponseEntity.ok(TaskResponse.from(task));
    }

    /**
     * タスクからタグを外す(タグ自体は tags テーブルに残り、他のタスクで使い回せる)。
     * タスクがない、またはそのタグが付いていなければ 404
     */
    @DeleteMapping("/{id}/tags/{tagId}")
    @Transactional
    public ResponseEntity<?> removeTag(@PathVariable("id") Long id, @PathVariable("tagId") Long tagId) {
        Task task = taskRepository.findById(id).orElse(null);
        if (task == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "タスクが見つかりません。"));
        }
        boolean removed = task.getTags().removeIf(tag -> tag.getId().equals(tagId));
        if (!removed) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "タグが見つかりません。"));
        }
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<Map<String, String>> badRequest(String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", message));
    }
}
