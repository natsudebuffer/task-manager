// タスク管理画面。データはすべて REST API (/api/tasks) 経由で読み書きする。
const API = '/api/tasks';

const form = document.getElementById('task-form');
const nameInput = document.getElementById('name');
const errorEl = document.getElementById('error');
const emptyEl = document.getElementById('empty');
const listEl = document.getElementById('task-list');

function showError(message) {
    errorEl.textContent = message;
    errorEl.hidden = !message;
}

// 一覧を取得して描画する(タスク名は textContent で入れ、HTML として解釈させない)
async function loadTasks() {
    const res = await fetch(API);
    if (!res.ok) {
        showError('タスク一覧を取得できませんでした。');
        return;
    }
    const tasks = await res.json();
    listEl.replaceChildren();
    emptyEl.hidden = tasks.length > 0;
    for (const task of tasks) {
        const li = document.createElement('li');

        const span = document.createElement('span');
        span.textContent = task.name;

        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'delete';
        button.textContent = '削除';
        button.addEventListener('click', () => deleteTask(task.id));

        li.append(span, button);
        listEl.append(li);
    }
}

async function deleteTask(id) {
    if (!confirm('このタスクを削除しますか?')) {
        return;
    }
    const res = await fetch(`${API}/${id}`, { method: 'DELETE' });
    // 404 は、すでに他で削除済みということなので一覧を更新すれば足りる
    if (!res.ok && res.status !== 404) {
        showError('タスクを削除できませんでした。');
        return;
    }
    showError('');
    await loadTasks();
}

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const res = await fetch(API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name: nameInput.value }),
    });
    if (!res.ok) {
        const body = await res.json().catch(() => ({}));
        showError(body.message || 'タスクを登録できませんでした。');
        return;
    }
    showError('');
    nameInput.value = '';
    nameInput.focus();
    await loadTasks();
});

loadTasks();
