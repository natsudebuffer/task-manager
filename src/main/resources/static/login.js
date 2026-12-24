// ログイン画面
const form = document.getElementById('login-form');
const loginIdInput = document.getElementById('loginId');
const passwordInput = document.getElementById('password');
const errorEl = document.getElementById('error');
const noticeEl = document.getElementById('notice');

// 新規登録のあとに移動してきたときは、登録できたことを知らせる
if (new URLSearchParams(window.location.search).get('registered')) {
    showMessage(noticeEl, '登録しました。IDとパスワードでログインしてください。');
}

// すでにログインしているなら、ログイン画面を見せずにタスク管理画面へ移動する
fetch('/api/auth/me').then((res) => {
    if (res.ok) {
        navigate('/');
    }
});

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    showMessage(errorEl, '');
    const res = await postJson('/api/auth/login', {
        loginId: loginIdInput.value,
        password: passwordInput.value,
    });
    if (!res.ok) {
        const body = await res.json().catch(() => ({}));
        showMessage(errorEl, body.message || 'ログインできませんでした。');
        passwordInput.value = '';
        passwordInput.focus();
        return;
    }
    navigate('/');
});
