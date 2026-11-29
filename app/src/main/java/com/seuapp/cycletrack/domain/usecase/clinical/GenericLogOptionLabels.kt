package com.seuapp.cycletrack.domain.usecase.clinical

import com.seuapp.cycletrack.domain.model.AppLocale

/**
 * Traduz para exibição as chaves estáveis das 9 categorias genéricas de registro
 * ("+ Mostrar todos os sintomas" em `LoggingScreen`: ovulação, sexo, humor, sintomas,
 * secreção, digestão, gravidez, outros, atividade física). Mesmo princípio de
 * [ClinicalOptionLabels]: a chave persistida nunca muda, só o texto exibido traduz; chave
 * sem mapeamento (dado legado) é devolvida sem alteração.
 */
object GenericLogOptionLabels {

    fun label(key: String, locale: AppLocale): String {
        if (locale == AppLocale.PT) return key
        return enToPt.entries.firstOrNull { it.value == key }?.key ?: key
    }

    private val enToPt: Map<String, String> = buildMap {
        // ---- Testes de ovulação ----
        put("Didn't test", "Não fiz testes")
        put("Test: positive", "Teste: positivo")
        put("Test: negative", "Teste: negativo")
        put("Confirmed by another method", "Confirmado por outro método")

        // ---- Sexo e libido ----
        put("Didn't have sex", "Não fiz sexo")
        put("Protected sex", "Sexo com proteção")
        put("Unprotected sex", "Sexo sem proteção")
        put("Oral sex", "Sexo oral")
        put("Anal sex", "Sexo anal")
        put("Masturbation", "Masturbação")
        put("Sensual touch", "Toque sensual")
        put("Sex toys", "Brinquedos sexuais")
        put("Orgasm", "Orgasmo")
        put("High libido", "Libido alta")
        put("Neutral libido", "Libido neutra")
        put("Low libido", "Libido baixa")

        // ---- Humor ----
        put("Calm", "Calma")
        put("Happy", "Feliz")
        put("Energetic", "Energética")
        put("Cheerful", "Alegre")
        put("Mood swings", "Mudanças de humor")
        put("Irritable", "Irritada")
        put("Sad", "Triste")
        put("Anxious", "Ansiosa")
        put("Discouraged", "Desanimada")
        put("Guilty", "Culpada")
        put("Obsessive thoughts", "Pensamentos obsessivos")
        put("Low energy", "Pouca energia")
        put("Apathetic", "Apática")
        put("Confused", "Confusa")
        put("Very self-critical", "Muito autocrítica")

        // ---- Sintomas ----
        put("Feeling fine", "Está tudo bem")
        put("Cramps", "Cólicas")
        put("Tender breasts", "Seios sensíveis")
        put("Headache", "Dor de cabeça")
        put("Acne", "Acne")
        put("Back pain", "Dor nas costas")
        put("Fatigue", "Fadiga")
        put("Cravings", "Desejos")
        put("Insomnia", "Insônia")
        put("Abdominal pain", "Dor abdominal")
        put("Vaginal itching", "Coceira vaginal")
        put("Vaginal dryness", "Ressecamento vaginal")

        // ---- Secreção vaginal ----
        put("No discharge", "Sem secreção")
        put("Pasty", "Pastosa")
        put("Watery", "Aquosa")
        put("Sticky", "Viscosa")
        put("Egg white", "Clara de ovo")
        put("Spotting", "Sangramento de escape")
        put("Unusual discharge", "Corrimento incomum")
        put("White and clumpy", "Branca grumosa")
        put("Gray", "Cinza")

        // ---- Digestão e fezes ----
        put("Nausea", "Náusea")
        put("Bloating", "Inchaço")
        put("Constipation", "Prisão de ventre")
        put("Diarrhea", "Diarreia")

        // ---- Testes de gravidez ----
        put("Positive", "Positivo")
        put("Negative", "Negativo")
        put("Faint line", "Linha fraca")

        // ---- Outros ----
        put("Travel", "Viagem")
        put("Stress", "Estresse")
        put("Meditation", "Meditação")
        put("Journaling", "Registros em diário")
        put("Kegel exercises", "Exercícios de Kegel")
        put("Breathing exercises", "Exercícios de respiração")
        put("Illness or injury", "Doença ou ferimento")
        put("Alcohol", "Álcool")

        // ---- Atividade física ----
        put("Didn't exercise", "Não me exercitei")
        put("Yoga", "Ioga")
        put("Gym", "Academia")
        put("Aerobics and dance", "Aeróbica e dança")
        put("Swimming", "Natação")
        put("Team sports", "Esportes de equipe")
        put("Running", "Corrida")
        put("Cycling", "Ciclismo")
        put("Walking", "Caminhada")
    }
}
