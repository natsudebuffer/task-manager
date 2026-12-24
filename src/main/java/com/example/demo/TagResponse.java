package com.example.demo;

/** タグのレスポンス(タスクに付いたタグを ID で指定して外せるよう、ID も返す) */
public record TagResponse(Long id, String name) {

    public static TagResponse from(Tag tag) {
        return new TagResponse(tag.getId(), tag.getName());
    }
}
