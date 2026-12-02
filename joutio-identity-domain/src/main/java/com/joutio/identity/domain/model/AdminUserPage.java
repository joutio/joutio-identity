package com.joutio.identity.domain.model;

import java.util.List;

/** Page de joueurs de la console : file des signalés ou catalogue des comptes. */
public record AdminUserPage(List<AdminUserResponse> content, int page, int size, long totalElements, int totalPages) {

    public AdminUserPage {
        content = content == null ? List.of() : List.copyOf(content);
    }

    public static AdminUserPage of(List<AdminUserResponse> content, int page, int size, long totalElements) {
        return new AdminUserPage(content, page, size, totalElements,
                size <= 0 ? 0 : (int) ((totalElements + size - 1) / size));
    }
}
