package com.seuapp.cycletrack.presentation.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

class ApplyAnswerTest {
    @Test
    fun `acumula respostas de escolha e seletores numericos`() {
        val initial = OnboardingAnswers()
        var answers = applyAnswer(initial, "goal", "acompanhar_gravidez")
        answers = applyAnswer(answers, "birthYear", "1995")
        answers = applyAnswer(answers, "cycleLength", "30")
        answers = applyAnswer(answers, "periodLength", "6")
        answers = applyAnswer(answers, "condicoes", "sop")
        answers = applyAnswer(answers, "contraceptivos", "pilula")
        answers = applyAnswer(answers, "semanaGravidez", "10")

        assertEquals(
            initial.copy(
                goal = "acompanhar_gravidez",
                birthYear = 1995,
                cycleLength = 30,
                periodLength = 6,
                conditionKey = "sop",
                contraceptiveKey = "pilula",
                pregnancyWeek = 10
            ),
            answers
        )
    }

    @Test
    fun `ignora respostas sem destino de persistencia`() {
        val answers = OnboardingAnswers(conditionKey = "sop")
        for (key in listOf("tentandoHa", "diasFerteis", "vitaminas", "privacy")) {
            assertEquals(answers, applyAnswer(answers, key, "1"))
        }
    }
}
