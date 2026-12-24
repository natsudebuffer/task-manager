package com.example.demo;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class TaskController {

    private static final int NAME_MAX_LENGTH = 255;

    private final TaskRepository taskRepository;

    public TaskController(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    /** タスク名の入力ページ */
    @GetMapping("/")
    public String form() {
        return "task-form";
    }

    /** 入力されたタスク名を tasks.name に保存し、一覧ページへ移動する */
    @PostMapping("/tasks")
    public String create(@RequestParam("name") String name, Model model) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty()) {
            model.addAttribute("error", "タスク名を入力してください。");
            return "task-form";
        }
        if (trimmed.length() > NAME_MAX_LENGTH) {
            model.addAttribute("error", "タスク名は" + NAME_MAX_LENGTH + "文字以内で入力してください。");
            model.addAttribute("name", trimmed);
            return "task-form";
        }
        Task task = new Task();
        task.setName(trimmed);
        taskRepository.save(task);
        return "redirect:/tasks";
    }

    /** 指定したタスクを削除し、一覧ページへ戻る(存在しない ID は何もしない) */
    @PostMapping("/tasks/{id}/delete")
    public String delete(@PathVariable("id") Long id) {
        taskRepository.deleteById(id);
        return "redirect:/tasks";
    }

    /** 入力されたタスクの一覧ページ(新しい順) */
    @GetMapping("/tasks")
    public String list(Model model) {
        model.addAttribute("tasks", taskRepository.findAllByOrderByIdDesc());
        return "task-list";
    }
}
