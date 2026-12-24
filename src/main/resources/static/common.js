// 全画面で共通の部品。API の呼び出しは、すべて apiFetch を通す。

// 画面を移動する(まとめておくことで、移動の処理を一か所で扱えるようにしている)
function navigate(url) {
    window.location.href = url;
}

// サーバーが Cookie(XSRF-TOKEN)で渡す CSRF トークンを読む
function csrfToken() {
    const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
    return match ? decodeURIComponent(match[1]) : '';
}

/**
 * fetch の代わりに使う。
 * - GET 以外には CSRF トークンを X-XSRF-TOKEN ヘッダーで付ける
 * - 401(ログインしていない / セッション切れ)ならログイン画面へ移動する。
 * - 403 も同じ。ほかの場所でログアウトすると CSRF トークンの Cookie も消えるため、
 *   開いたままの画面から操作すると 401 ではなく 403 で拒否される(この API は、他の理由では 403 を返さない)。
 *   ログイン画面へ移動すれば、トークンが発行し直される
 * - ログイン API のように 401 を自分で扱う呼び出しは、options.noRedirect = true にする
 */
async function apiFetch(url, options = {}) {
    const { noRedirect, ...fetchOptions } = options;
    const method = (fetchOptions.method || 'GET').toUpperCase();
    const headers = { ...(fetchOptions.headers || {}) };
    if (method !== 'GET') {
        headers['X-XSRF-TOKEN'] = csrfToken();
    }
    const res = await fetch(url, { ...fetchOptions, headers });
    if ((res.status === 401 || res.status === 403) && !noRedirect) {
        navigate('/login.html');
    }
    return res;
}

// 画面のメッセージ欄(<p class="error"> など)に文字を出す。空文字なら隠す
function showMessage(element, message) {
    element.textContent = message;
    element.hidden = !message;
}

// 認証用 API(ログイン・新規登録)に JSON を送る
function postJson(url, body) {
    return apiFetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
        noRedirect: true,
    });
}
