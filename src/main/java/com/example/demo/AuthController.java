package com.example.demo;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ログイン・新規登録・ログイン中のユーザー確認の REST API(ログアウトは SecurityConfig の POST /api/auth/logout) */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** ID・パスワードに使える文字(半角の英数字のみ。全角や記号、空白は不可) */
    private static final Pattern ALPHANUMERIC = Pattern.compile("[A-Za-z0-9]+");
    private static final int LOGIN_ID_MIN = 4;
    private static final int LOGIN_ID_MAX = 50;
    private static final int PASSWORD_MIN = 8;
    /** BCrypt が扱えるのは先頭 72 バイトまで。英数字は 1 文字 1 バイトなので、余裕を持たせて 64 文字までにする */
    private static final int PASSWORD_MAX = 64;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();

    public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager, SecurityContextRepository securityContextRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    /**
     * 新規登録。ID・パスワードは英数字のみ(ID は 4〜50 文字、パスワードは 8〜64 文字)。
     * 入力が不正なら 400、ID がすでに使われていれば 409。パスワードは BCrypt でハッシュ化して保存する
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody AuthRequest request) {
        String loginId = request == null || request.loginId() == null ? "" : request.loginId();
        String password = request == null || request.password() == null ? "" : request.password();

        if (loginId.isEmpty()) {
            return message(HttpStatus.BAD_REQUEST, "IDを入力してください。");
        }
        if (!isAlphanumeric(loginId, LOGIN_ID_MIN, LOGIN_ID_MAX)) {
            return message(HttpStatus.BAD_REQUEST,
                    "IDは半角の英数字のみ、" + LOGIN_ID_MIN + "〜" + LOGIN_ID_MAX + "文字で入力してください。");
        }
        if (password.isEmpty()) {
            return message(HttpStatus.BAD_REQUEST, "パスワードを入力してください。");
        }
        if (!isAlphanumeric(password, PASSWORD_MIN, PASSWORD_MAX)) {
            return message(HttpStatus.BAD_REQUEST,
                    "パスワードは半角の英数字のみ、" + PASSWORD_MIN + "〜" + PASSWORD_MAX + "文字で入力してください。");
        }
        if (userRepository.findByLoginId(loginId).isPresent()) {
            return message(HttpStatus.CONFLICT, "このIDはすでに使われています。");
        }

        User user = new User();
        user.setLoginId(loginId);
        user.setPassword(passwordEncoder.encode(password));
        try {
            User saved = userRepository.save(user);
            return ResponseEntity.created(URI.create("/api/auth/me"))
                    .body(new UserResponse(saved.getId(), saved.getLoginId()));
        } catch (DataIntegrityViolationException e) {
            // 同時に同じ ID が登録された場合(users.login_id の一意制約)
            return message(HttpStatus.CONFLICT, "このIDはすでに使われています。");
        }
    }

    /**
     * ログイン。成功するとセッションを作り、ログイン中のユーザーを返す。
     * ID が存在しない場合も、パスワードが違う場合も、同じメッセージの 401 を返す(ID の有無を推測させないため)
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody AuthRequest request, HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String loginId = request == null || request.loginId() == null ? "" : request.loginId();
        String password = request == null || request.password() == null ? "" : request.password();
        if (loginId.isEmpty() || password.isEmpty()) {
            return message(HttpStatus.BAD_REQUEST, "IDとパスワードを入力してください。");
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(loginId, password));
        } catch (AuthenticationException e) {
            return message(HttpStatus.UNAUTHORIZED, "IDまたはパスワードが違います。");
        }

        // セッション固定攻撃への対策: ログイン前のセッションがあれば、ID を発行し直す
        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
        }
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        AppUserDetails user = (AppUserDetails) authentication.getPrincipal();
        return ResponseEntity.ok(new UserResponse(user.getId(), user.getUsername()));
    }

    /** ログイン中のユーザー(未ログインなら 401) */
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AppUserDetails user) {
        return new UserResponse(user.getId(), user.getUsername());
    }

    private static boolean isAlphanumeric(String text, int min, int max) {
        return text.length() >= min && text.length() <= max && ALPHANUMERIC.matcher(text).matches();
    }

    private static ResponseEntity<Map<String, String>> message(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}
