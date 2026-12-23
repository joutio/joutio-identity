package com.joutio.identity.domain.model;

/** Le client du joueur qui se connecte : il dit ce que la connexion achevée rend (session web ou jetons natifs). */
public enum SignInChannel {
    /** L'app web : la connexion achevée ouvre la session interactive, puis le flux OIDC standard. */
    WEB,
    /** L'app mobile : la connexion achevée rend les jetons. */
    MOBILE
}
