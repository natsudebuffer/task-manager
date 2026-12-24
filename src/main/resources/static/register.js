// 新規登録画面
const form = document.getElementById('register-form');
const loginIdInput = document.getElementById('loginId');
const passwordInput = document.getElementById('password');
const errorEl = document.getElementById('error');

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    showMessage(errorEl, '');
    const res = await postJson('/api/auth/register', {
        loginId: loginIdInput.value,
        password: passwordInput.value,
    });
    if (!res.ok) {
        const body = await res.json().catch(() => ({}));
        showMessage(errorEl, body.message || '登録できませんでした。');
        return;
    }
    // 登録できたら、ログイン画面へ移動する(登録したIDとパスワードでログインしてもらう)
    navigate('/login.html?registered=1');
});
