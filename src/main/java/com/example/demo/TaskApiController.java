package com.example.demo;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

/** タスクの REST API(JSON)。画面はこの API を fetch で呼び出す。ログイン中のユーザー自身のタスクだけを扱う */
@RestController
@RequestMapping("/api/tasks")
public class TaskApiController {

    private static final int NAME_MAX_LENGTH = 255;
    private static final int TAG_NAME_MAX_LENGTH = 50;

    private final TaskRepository taskRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;

    public TaskApiController(TaskRepository taskRepository, TagRepository tagRepository,
            UserRepository userRepository) {
        this.taskRepository = taskRepository;
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
    }

    /**
     * タスク一覧。並び順は sort で指定する。
     * <ul>
     *   <li>(省略)/ created: 登録が新しい順</li>
     *   <li>created_asc: 登録が古い順</li>
     *   <li>due_asc: 期日が近い(早い)順</li>
     *   <li>due_desc: 期日が遠い(遅い)順</li>
     * </ul>
     * 期日順のとき、期日が未設定のタスクは常に最後に並ぶ。期日が同じタスクは登録が新しい順。
     * q を指定すると、タスク名またはタグ名に q を含むタスクだけに絞り込む(前後の空白は無視、空なら全件)。
     * sort の値が不正なら 400
     */
    @GetMapping
    public ResponseEntity<?> list(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "sort", required = false) String sort) {
        Comparator<Task> order;
        switch (sort == null ? "" : sort) {
            case "", "created" -> order = null;
            case "created_asc" -> order = Comparator.comparing(Task::getId);
            case "due_asc" -> order = Comparator.comparing(Task::getDueAt,
                    Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder()));
            case "due_desc" -> order = Comparator.comparing(Task::getDueAt,
                    Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()));
            default -> {
                return badRequest("sort は created、created_asc、due_asc、due_desc のいずれかを指定してください。");
            }
        }
        String keyword = q == null ? "" : q.strip();
        List<Task> tasks = keyword.isEmpty()
                ? taskRepository.findAllByUserIdOrderByIdDesc(user.getId())
                : taskRepository.search(user.getId(), "%" + escapeLike(keyword) + "%");
        // 取得した時点で「登録が新しい順」。stream の sorted は安定ソートなので、期日が同じなら新しい順のまま残る
        Stream<Task> stream = tasks.stream();
        if (order != null) {
            stream = stream.sorted(order);
        }
        return ResponseEntity.ok(stream.map(TaskResponse::from).toList());
    }

    /** LIKE の特殊文字(% _)と、エスケープ文字(!)を、文字そのものとして扱えるようにする */
    private static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    /** タスクを登録する。入力が不正なら 400 */
    @PostMapping
    public ResponseEntity<?> create(@AuthenticationPrincipal AppUserDetails user, @RequestBody TaskRequest request) {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            return badRequest("タスク名を入力してください。");
        }
        if (name.length() > NAME_MAX_LENGTH) {
            return badRequest("タスク名は" + NAME_MAX_LENGTH + "文字以内で入力してください。");
        }
        Task task = new Task();
        task.setName(name);
        task.setUser(userRepository.getReferenceById(user.getId()));
        Task saved = taskRepository.save(task);
        return ResponseEntity.created(URI.create("/api/tasks/" + saved.getId())).body(TaskResponse.from(saved));
    }

    /** タスクを削除する。存在しない ID、または他のユーザーのタスクは 404 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AppUserDetails user, @PathVariable("id") Long id) {
        Task task = taskRepository.findByIdAndUserId(id, user.getId()).orElse(null);
        if (task == null) {
            return ResponseEntity.notFound().build();
        }
        taskRepository.delete(task);
        return ResponseEntity.noContent().build();
    }

    /**
     * タスクの期日を設定する。dueAt が null なら期日を解除する。
     * 日時の形式が不正(存在しない日付を含む)なら 400、タスクがない(他のユーザーのタスクを含む)なら 404
     */
    @PutMapping("/{id}/due")
    @Transactional
    public ResponseEntity<?> setDue(@AuthenticationPrincipal AppUserDetails user, @PathVariable("id") Long id,
            @RequestBody DueRequest request) {
        Task task = taskRepository.findByIdAndUserId(id, user.getId()).orElse(null);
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
    public ResponseEntity<?> addTag(@AuthenticationPrincipal AppUserDetails user, @PathVariable("id") Long id,
            @RequestBody TagRequest request) {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            return badRequest("タグを入力してください。");
        }
        if (name.length() > TAG_NAME_MAX_LENGTH) {
            return badRequest("タグは" + TAG_NAME_MAX_LENGTH + "文字以内で入力してください。");
        }
        Task task = taskRepository.findByIdAndUserId(id, user.getId()).orElse(null);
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
    public ResponseEntity<?> removeTag(@AuthenticationPrincipal AppUserDetails user, @PathVariable("id") Long id,
            @PathVariable("tagId") Long tagId) {
        Task task = taskRepository.findByIdAndUserId(id, user.getId()).orElse(null);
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
