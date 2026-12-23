package com.joutio.identity.infrastructure.in.web;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** La date de naissance d'une connexion en cours ({@code BIRTH_DATE}). */
public record BirthDateRequest(@NotNull LocalDate birthDate) {
}
