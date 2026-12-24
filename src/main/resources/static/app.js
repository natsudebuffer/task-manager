// タスク管理画面。データはすべて REST API (/api/tasks) 経由で読み書きする。
const API = '/api/tasks';

const form = document.getElementById('task-form');
const nameInput = document.getElementById('name');
const errorEl = document.getElementById('error');
const emptyEl = document.getElementById('empty');
const listEl = document.getElementById('task-list');

// 選択中のタスク ID(タグ入力欄を表示する対象)
let selectedId = null;
// 再描画のあとにタグ入力欄へフォーカスを戻すかどうか
let focusTagInput = false;

function showError(message) {
    errorEl.textContent = message;
    errorEl.hidden = !message;
}

// 一覧を取得して描画する(文字列はすべて textContent で入れ、HTML として解釈させない)
async function loadTasks() {
    const res = await fetch(API);
    if (!res.ok) {
        showError('タスク一覧を取得できませんでした。');
        return;
    }
    const tasks = await res.json();
    if (!tasks.some((task) => task.id === selectedId)) {
        selectedId = null;
    }
    listEl.replaceChildren();
    emptyEl.hidden = tasks.length > 0;
    for (const task of tasks) {
        listEl.append(renderTask(task));
    }
    if (focusTagInput) {
        focusTagInput = false;
        const input = listEl.querySelector('.tag-form input');
        if (input) {
            input.focus();
        }
    }
}

function renderTask(task) {
    const li = document.createElement('li');
    const selected = task.id === selectedId;
    li.className = selected ? 'selected' : '';

    const row = document.createElement('div');
    row.className = 'task-row';

    // タスク名はボタンにして、クリックでもキーボードでも選択できるようにする
    const nameButton = document.createElement('button');
    nameButton.type = 'button';
    nameButton.className = 'task-name';
    nameButton.textContent = task.name;
    nameButton.setAttribute('aria-expanded', String(selected));
    nameButton.addEventListener('click', () => selectTask(task.id));

    const deleteButton = document.createElement('button');
    deleteButton.type = 'button';
    deleteButton.className = 'delete';
    deleteButton.textContent = '削除';
    deleteButton.addEventListener('click', () => deleteTask(task.id));

    row.append(nameButton, deleteButton);
    li.append(row);

    if (task.tags.length > 0) {
        const tagsEl = document.createElement('ul');
        tagsEl.className = 'tags';
        for (const tag of task.tags) {
            const chip = document.createElement('li');

            const label = document.createElement('span');
            label.textContent = tag.name;

            const removeButton = document.createElement('button');
            removeButton.type = 'button';
            removeButton.className = 'tag-remove';
            removeButton.textContent = '×';
            removeButton.setAttribute('aria-label', `タグ「${tag.name}」を外す`);
            removeButton.addEventListener('click', () => removeTag(task.id, tag.id));

            chip.append(label, removeButton);
            tagsEl.append(chip);
        }
        li.append(tagsEl);
    }

    if (selected) {
        li.append(renderTagForm(task));
    }
    return li;
}

function renderTagForm(task) {
    const tagForm = document.createElement('form');
    tagForm.className = 'tag-form';

    const input = document.createElement('input');
    input.type = 'text';
    input.maxLength = 50;
    input.placeholder = 'タグを入力';
    input.autocomplete = 'off';
    input.setAttribute('aria-label', `「${task.name}」に付けるタグ`);

    const button = document.createElement('button');
    button.type = 'submit';
    button.textContent = '追加';

    const error = document.createElement('p');
    error.className = 'error';
    error.hidden = true;

    tagForm.append(input, button, error);
    tagForm.addEventListener('submit', async (event) => {
        event.preventDefault();
        const res = await fetch(`${API}/${task.id}/tags`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ name: input.value }),
        });
        if (!res.ok) {
            const body = await res.json().catch(() => ({}));
            error.textContent = body.message || 'タグを追加できませんでした。';
            error.hidden = false;
            // タスクが他で削除されていた場合は、一覧を更新して選択を解除する
            if (res.status === 404) {
                await loadTasks();
            }
            return;
        }
        focusTagInput = true;
        await loadTasks();
    });
    return tagForm;
}

// 同じタスクをもう一度クリックすると選択を解除する
async function selectTask(id) {
    selectedId = selectedId === id ? null : id;
    focusTagInput = selectedId !== null;
    await loadTasks();
}

// タスクからタグを外す。選択状態は保ったまま一覧を更新する
async function removeTag(taskId, tagId) {
    const res = await fetch(`${API}/${taskId}/tags/${tagId}`, { method: 'DELETE' });
    // 404 は、すでに他で外されている(またはタスクが削除済み)ということなので一覧を更新すれば足りる
    if (!res.ok && res.status !== 404) {
        showError('タグを外せませんでした。');
        return;
    }
    showError('');
    await loadTasks();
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
