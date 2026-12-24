-- ログイン管理
CREATE TABLE IF NOT EXISTS users (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    login_id  VARCHAR(50)  NOT NULL,
    password  VARCHAR(255) NOT NULL COMMENT 'ハッシュ化したパスワードを保存する',
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_login_id (login_id)
) ENGINE=InnoDB;

-- タスク管理
CREATE TABLE IF NOT EXISTS tasks (
    id       BIGINT       NOT NULL AUTO_INCREMENT,
    user_id  BIGINT       NULL COMMENT 'ログイン機能の実装後に NOT NULL へ変更する',
    name     VARCHAR(255) NOT NULL,
    due_at   DATETIME     NULL COMMENT '期限',
    PRIMARY KEY (id),
    KEY idx_tasks_user_due (user_id, due_at),
    CONSTRAINT fk_tasks_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- タグ(1タスクに複数付けられるよう、別テーブル + 中間テーブルで管理)
CREATE TABLE IF NOT EXISTS tags (
    id    BIGINT       NOT NULL AUTO_INCREMENT,
    name  VARCHAR(50)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tags_name (name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS task_tags (
    task_id  BIGINT NOT NULL,
    tag_id   BIGINT NOT NULL,
    PRIMARY KEY (task_id, tag_id),
    KEY idx_task_tags_tag (tag_id),
    CONSTRAINT fk_task_tags_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_tags_tag  FOREIGN KEY (tag_id)  REFERENCES tags (id)  ON DELETE CASCADE
) ENGINE=InnoDB;
