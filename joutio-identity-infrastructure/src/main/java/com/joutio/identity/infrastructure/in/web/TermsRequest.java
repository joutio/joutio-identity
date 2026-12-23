package com.joutio.identity.infrastructure.in.web;

import jakarta.validation.constraints.NotBlank;

/** Les CGU acceptées par une connexion en cours ({@code TERMS}) : la version lue par le joueur. */
public record TermsRequest(@NotBlank String version) {
}
