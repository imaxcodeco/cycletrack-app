package com.seuapp.cycletrack.presentation.ui.logging

/**
 * Seção específica da tela de Registrar para abrir direto via atalho (Home, Métodos
 * Contraceptivos), em vez de cair sempre na navegação genérica da tela.
 *
 * [categoryKey] casa com [LogCategory.key] em LoggingScreen.kt — usado para rolar até a
 * seção certa quando ela é revelada via "Mostrar todos os sintomas".
 */
enum class LoggingSection(val routeValue: String, val categoryKey: String) {
    SYMPTOMS("symptoms", "Sintomas"),
    SEX("sex", "Sexo e libido"),
    PREGNANCY_TEST("pregnancy_test", "Testes de gravidez");

    companion object {
        fun fromRouteValue(value: String?): LoggingSection? = entries.find { it.routeValue == value }
    }
}
