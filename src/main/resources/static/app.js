// タスク管理画面。データはすべて REST API (/api/tasks) 経由で読み書きする。
const API = '/api/tasks';

const form = document.getElementById('task-form');
const nameInput = document.getElementById('name');
const errorEl = document.getElementById('error');
const emptyEl = document.getElementById('empty');
const listEl = document.getElementById('task-list');
const searchInput = document.getElementById('search');
const sortSelect = document.getElementById('sort');
const currentUserEl = document.getElementById('current-user');
const logoutButton = document.getElementById('logout');

// 選択中のタスク ID(タグ入力欄を表示する対象)
let selectedId = null;
// 再描画のあとにタグ入力欄へフォーカスを戻すかどうか
let focusTagInput = false;
// 最新の一覧取得リクエストの番号(入力が速いときに、古い応答で画面を上書きしないため)
let latestLoad = 0;

function showError(message) {
    showMessage(errorEl, message);
}

// ログイン中のユーザー名を表示する(未ログインなら apiFetch がログイン画面へ移動する)
async function loadCurrentUser() {
    const res = await apiFetch('/api/auth/me');
    if (res.ok) {
        const me = await res.json();
        currentUserEl.textContent = me.loginId;
    }
}

logoutButton.addEventListener('click', async () => {
    await apiFetch('/api/auth/logout', { method: 'POST', noRedirect: true });
    navigate('/login.html');
});

// 一覧を取得して描画する(文字列はすべて textContent で入れ、HTML として解釈させない)。
// 検索欄に入力があれば、タスク名またはタグで絞り込み、並び順の選択に従って並べる
async function loadTasks() {
    const keyword = searchInput.value.trim();
    const params = new URLSearchParams();
    if (keyword) {
        params.set('q', keyword);
    }
    if (sortSelect.value !== 'created') {
        params.set('sort', sortSelect.value);
    }
    const query = params.toString();
    const loadNo = ++latestLoad;
    const res = await apiFetch(query ? `${API}?${query}` : API);
    if (loadNo !== latestLoad) {
        return;
    }
    if (!res.ok) {
        showError('タスク一覧を取得できませんでした。');
        return;
    }
    const tasks = await res.json();
    if (loadNo !== latestLoad) {
        return;
    }
    if (!tasks.some((task) => task.id === selectedId)) {
        selectedId = null;
    }
    listEl.replaceChildren();
    emptyEl.textContent = keyword ? '該当するタスクはありません。' : '登録されたタスクはありません。';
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

    if (task.dueAt) {
        const due = document.createElement('p');
        due.className = 'due';
        due.textContent = `期日: ${formatDue(parseDue(task.dueAt))}`;
        li.append(due);
    }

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
        li.append(renderDueForm(task), renderTagForm(task));
    }
    return li;
}

// ---- 期日(年・月・日・時を選択式で入力する) ----

const pad2 = (n) => String(n).padStart(2, '0');

// "2026-12-31T17:00:00" → { year, month, day, hour, minute }
function parseDue(text) {
    const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(text || '');
    if (!m) {
        return null;
    }
    return { year: +m[1], month: +m[2], day: +m[3], hour: +m[4], minute: +m[5] };
}

function formatDue(d) {
    return `${d.year}年${d.month}月${d.day}日 ${pad2(d.hour)}:${pad2(d.minute)}`;
}

function daysInMonth(year, month) {
    return new Date(year, month, 0).getDate();
}

function makeSelect(label, from, to, selected, suffix) {
    const select = document.createElement('select');
    select.setAttribute('aria-label', label);
    fillSelect(select, from, to, selected, suffix);
    return select;
}

function fillSelect(select, from, to, selected, suffix) {
    select.replaceChildren();
    for (let v = from; v <= to; v++) {
        const option = document.createElement('option');
        option.value = String(v);
        option.textContent = `${v}${suffix}`;
        option.selected = v === selected;
        select.append(option);
    }
}

function renderDueForm(task) {
    const now = new Date();
    const current = parseDue(task.dueAt) || {
        year: now.getFullYear(),
        month: now.getMonth() + 1,
        day: now.getDate(),
        hour: now.getHours(),
    };
    // 選べる年は「去年〜10年後」。すでに範囲外の期日が入っている場合も、その年は選べるようにする
    const yearFrom = Math.min(now.getFullYear() - 1, current.year);
    const yearTo = Math.max(now.getFullYear() + 10, current.year);

    const dueForm = document.createElement('form');
    dueForm.className = 'due-form';

    const label = document.createElement('span');
    label.className = 'due-label';
    label.textContent = '期日';

    const yearSelect = makeSelect('年', yearFrom, yearTo, current.year, '年');
    const monthSelect = makeSelect('月', 1, 12, current.month, '月');
    const daySelect = makeSelect('日', 1, daysInMonth(current.year, current.month), current.day, '日');
    const hourSelect = makeSelect('時', 0, 23, current.hour, '時');

    // 年・月を変えたら、その月の日数に合わせて「日」の選択肢を作り直す(2月30日などを選べなくする)
    const refreshDays = () => {
        const last = daysInMonth(+yearSelect.value, +monthSelect.value);
        const day = Math.min(+daySelect.value, last);
        fillSelect(daySelect, 1, last, day, '日');
    };
    yearSelect.addEventListener('change', refreshDays);
    monthSelect.addEventListener('change', refreshDays);

    const setButton = document.createElement('button');
    setButton.type = 'submit';
    setButton.textContent = '設定';

    const error = document.createElement('p');
    error.className = 'error';
    error.hidden = true;

    dueForm.append(label, yearSelect, monthSelect, daySelect, hourSelect, setButton);

    if (task.dueAt) {
        const clearButton = document.createElement('button');
        clearButton.type = 'button';
        clearButton.className = 'secondary';
        clearButton.textContent = '解除';
        clearButton.addEventListener('click', () => saveDue(task.id, null, error));
        dueForm.append(clearButton);
    }
    dueForm.append(error);

    dueForm.addEventListener('submit', (event) => {
        event.preventDefault();
        const dueAt = `${yearSelect.value}-${pad2(monthSelect.value)}-${pad2(daySelect.value)}T${pad2(hourSelect.value)}:00:00`;
        saveDue(task.id, dueAt, error);
    });
    return dueForm;
}

async function saveDue(taskId, dueAt, errorEl) {
    const res = await apiFetch(`${API}/${taskId}/due`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ dueAt }),
    });
    if (!res.ok) {
        const body = await res.json().catch(() => ({}));
        errorEl.textContent = body.message || '期日を設定できませんでした。';
        errorEl.hidden = false;
        // タスクが他で削除されていた場合は、一覧を更新して選択を解除する
        if (res.status === 404) {
            await loadTasks();
        }
        return;
    }
    await loadTasks();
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
        const res = await apiFetch(`${API}/${task.id}/tags`, {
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
    const res = await apiFetch(`${API}/${taskId}/tags/${tagId}`, { method: 'DELETE' });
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
    const res = await apiFetch(`${API}/${id}`, { method: 'DELETE' });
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
    const res = await apiFetch(API, {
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
    // 絞り込み中でも、登録したタスクが一覧に見えるように検索欄を空にする
    searchInput.value = '';
    await loadTasks();
});

// 並び順を変えたら、すぐに一覧を取得し直す
sortSelect.addEventListener('change', loadTasks);

// 入力が止まってから 250ms 後に絞り込む
let searchTimer = null;
searchInput.addEventListener('input', () => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(loadTasks, 250);
});

loadCurrentUser();
loadTasks();
