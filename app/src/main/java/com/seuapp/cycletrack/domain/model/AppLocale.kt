package com.seuapp.cycletrack.domain.model

/**
 * Idioma ativo do app, independente de Android (sem [java.util.Locale]/Context) para que
 * a camada de domínio (cálculo e formatação do relatório clínico) permaneça pura e
 * testável sem depender de recursos Android. A camada de apresentação resolve o idioma do
 * sistema/preferência do usuário e mapeia para este enum (ver `util.AppLanguage`).
 */
enum class AppLocale {
    PT,
    EN,
}
