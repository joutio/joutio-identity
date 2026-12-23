package com.joutio.identity.infrastructure.in.web;

import jakarta.validation.constraints.NotBlank;

/** Reprise d'une session mobile refusée au rafraîchissement ({@code interaction_required}). */
public record ResumeRequest(@NotBlank String refreshToken) {
}
