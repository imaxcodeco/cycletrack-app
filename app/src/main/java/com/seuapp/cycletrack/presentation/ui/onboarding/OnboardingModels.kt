package com.seuapp.cycletrack.presentation.ui.onboarding

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PregnantWoman
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import com.seuapp.cycletrack.R

data class ChoiceOption(
    val key: String,
    val text: String,
    val explanation: String? = null
)

data class GridOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

sealed class OnboardingStep {
    data class Illustration(
        @DrawableRes val image: Int?,
        val title: String,
        val subtitle: String,
        val buttonText: String,
        val bullets: List<String> = emptyList()
    ) : OnboardingStep()

    data class SingleChoice(
        val title: String,
        val subtitle: String,
        val options: List<ChoiceOption>,
        val resultKey: String
    ) : OnboardingStep()

    data class MultiChoiceGrid(
        val title: String,
        val subtitle: String,
        val options: List<GridOption>,
        val resultKey: String
    ) : OnboardingStep()

    data class WheelPicker(
        val title: String,
        val subtitle: String,
        val options: List<String>,
        val resultKey: String
    ) : OnboardingStep()

    data class PeriodCalendar(
        val title: String,
        val subtitle: String
    ) : OnboardingStep()

    data class HeightWeight(
        val title: String,
        val subtitle: String
    ) : OnboardingStep()

    object NotificationPriming : OnboardingStep()

    object PercentLoading : OnboardingStep()
}

const val GOAL_PERIOD = "monitorar_menstruacao"
const val GOAL_PREGNANT = "engravidar"
const val GOAL_EXPECTING = "acompanhar_gravidez"
const val GOAL_BODY = "entender_corpo"

/**
 * Passos do onboarding em texto plano (não Composable), por isso recebem [Context] e
 * resolvem via `context.getString(...)` em vez de `stringResource()`.
 */
fun introSteps(context: Context): List<OnboardingStep> {
    val advance = context.getString(R.string.onboarding_button_advance)
    return listOf(
        OnboardingStep.Illustration(
            // Logomarca no lugar da ilustração infantil anterior (mais alinhado à identidade).
            image = R.drawable.logo_cycletrack,
            title = context.getString(R.string.onboarding_welcome_title),
            subtitle = context.getString(R.string.onboarding_welcome_subtitle),
            buttonText = advance,
        ),
        OnboardingStep.SingleChoice(
            title = context.getString(R.string.onboarding_privacy_title),
            subtitle = context.getString(R.string.onboarding_privacy_subtitle),
            options = listOf(ChoiceOption("agree", context.getString(R.string.onboarding_privacy_agree))),
            resultKey = "privacy"
        ),
        OnboardingStep.WheelPicker(
            title = context.getString(R.string.onboarding_birth_year_title),
            subtitle = context.getString(R.string.onboarding_birth_year_subtitle),
            options = (2010 downTo 1950).map { it.toString() },
            resultKey = "birthYear"
        ),
        OnboardingStep.MultiChoiceGrid(
            title = context.getString(R.string.onboarding_goal_title),
            subtitle = context.getString(R.string.onboarding_goal_subtitle),
            options = listOf(
                GridOption(GOAL_PERIOD, context.getString(R.string.onboarding_goal_period), Icons.Filled.WaterDrop),
                GridOption(GOAL_PREGNANT, context.getString(R.string.onboarding_goal_pregnant), Icons.Filled.Favorite),
                GridOption(GOAL_EXPECTING, context.getString(R.string.onboarding_goal_expecting), Icons.Filled.PregnantWoman),
                GridOption(GOAL_BODY, context.getString(R.string.onboarding_goal_body), Icons.Filled.Spa)
            ),
            resultKey = "goal"
        ),
        OnboardingStep.WheelPicker(
            title = context.getString(R.string.onboarding_cycle_length_title),
            subtitle = context.getString(R.string.onboarding_cycle_length_subtitle),
            options = (21..40).map { it.toString() },
            resultKey = "cycleLength"
        ),
        OnboardingStep.WheelPicker(
            title = context.getString(R.string.onboarding_period_length_title),
            subtitle = context.getString(R.string.onboarding_period_length_subtitle),
            options = (3..7).map { it.toString() },
            resultKey = "periodLength"
        ),
        OnboardingStep.PeriodCalendar(
            title = context.getString(R.string.onboarding_period_calendar_title),
            subtitle = context.getString(R.string.onboarding_period_calendar_subtitle)
        )
    )
}

fun trackSteps(goal: String, context: Context): List<OnboardingStep> {
    val advance = context.getString(R.string.onboarding_button_advance)
    return when (goal) {
        GOAL_PREGNANT -> listOf(
            OnboardingStep.SingleChoice(
                title = context.getString(R.string.onboarding_trying_how_long_title),
                subtitle = context.getString(R.string.onboarding_trying_how_long_subtitle),
                options = listOf(
                    ChoiceOption("acabei", context.getString(R.string.onboarding_trying_just_started)),
                    ChoiceOption(
                        "3m",
                        context.getString(R.string.onboarding_trying_0_3m),
                        context.getString(R.string.onboarding_trying_0_3m_explanation),
                    ),
                    ChoiceOption(
                        "6m",
                        context.getString(R.string.onboarding_trying_3_6m),
                        context.getString(R.string.onboarding_trying_3_6m_explanation),
                    ),
                    ChoiceOption("1a", context.getString(R.string.onboarding_trying_6m_1y))
                ),
                resultKey = "tentandoHa"
            ),
            OnboardingStep.SingleChoice(
                title = context.getString(R.string.onboarding_fertile_days_title),
                subtitle = context.getString(R.string.onboarding_fertile_days_subtitle),
                options = listOf(
                    ChoiceOption("sim", context.getString(R.string.onboarding_yes)),
                    ChoiceOption("nao", context.getString(R.string.onboarding_no)),
                    ChoiceOption(
                        "naosei",
                        context.getString(R.string.onboarding_fertile_days_unsure),
                        context.getString(R.string.onboarding_fertile_days_unsure_explanation),
                    )
                ),
                resultKey = "diasFerteis"
            ),
            OnboardingStep.SingleChoice(
                title = context.getString(R.string.onboarding_prenatal_vitamins_title),
                subtitle = context.getString(R.string.onboarding_prenatal_vitamins_subtitle),
                options = listOf(
                    ChoiceOption("sim", context.getString(R.string.onboarding_prenatal_vitamins_yes)),
                    ChoiceOption(
                        "nao",
                        context.getString(R.string.onboarding_no),
                        context.getString(R.string.onboarding_prenatal_vitamins_no_explanation),
                    )
                ),
                resultKey = "vitaminas"
            ),
            OnboardingStep.Illustration(
                image = R.drawable.onboarding_pregnancy,
                title = context.getString(R.string.onboarding_pregnancy_track_title),
                subtitle = context.getString(R.string.onboarding_pregnancy_track_subtitle),
                buttonText = advance,
            )
        )
        GOAL_EXPECTING -> listOf(
            OnboardingStep.WheelPicker(
                title = context.getString(R.string.onboarding_pregnancy_week_title),
                subtitle = context.getString(R.string.onboarding_pregnancy_week_subtitle),
                options = (1..42).map { it.toString() },
                resultKey = "semanaGravidez"
            ),
            OnboardingStep.Illustration(
                image = R.drawable.onboarding_pregnancy,
                title = context.getString(R.string.onboarding_pregnancy_support_title),
                subtitle = context.getString(R.string.onboarding_pregnancy_support_subtitle),
                buttonText = advance,
            )
        )
        else -> listOf(
            OnboardingStep.SingleChoice(
                title = context.getString(R.string.onboarding_contraceptives_title),
                subtitle = context.getString(R.string.onboarding_contraceptives_subtitle),
                options = listOf(
                    ChoiceOption("nao", context.getString(R.string.onboarding_no)),
                    ChoiceOption("usando", context.getString(R.string.onboarding_contraceptives_using)),
                    ChoiceOption("pilula", context.getString(R.string.onboarding_contraceptives_pill)),
                    ChoiceOption("diu", context.getString(R.string.onboarding_contraceptives_iud))
                ),
                resultKey = "contraceptivos"
            ),
            OnboardingStep.SingleChoice(
                title = context.getString(R.string.onboarding_conditions_title),
                subtitle = context.getString(R.string.onboarding_conditions_subtitle),
                options = listOf(
                    ChoiceOption("nenhuma", context.getString(R.string.onboarding_conditions_none)),
                    ChoiceOption("endometriose", context.getString(R.string.onboarding_conditions_endo)),
                    ChoiceOption("sop", context.getString(R.string.onboarding_conditions_pcos)),
                    ChoiceOption("naosei", context.getString(R.string.onboarding_conditions_unsure))
                ),
                resultKey = "condicoes"
            ),
            OnboardingStep.Illustration(
                image = R.drawable.illustration_body_signs,
                title = context.getString(R.string.onboarding_body_signs_title),
                subtitle = context.getString(R.string.onboarding_body_signs_subtitle),
                buttonText = advance,
            )
        )
    }
}

fun closingSteps(context: Context): List<OnboardingStep> {
    val advance = context.getString(R.string.onboarding_button_advance)
    return listOf(
        OnboardingStep.HeightWeight(
            title = context.getString(R.string.onboarding_height_weight_title),
            subtitle = context.getString(R.string.onboarding_height_weight_subtitle)
        ),
        OnboardingStep.NotificationPriming,
        OnboardingStep.PercentLoading,
        OnboardingStep.Illustration(
            image = null, // Usa o CheckCircle do tema.
            title = context.getString(R.string.onboarding_profile_ready_title),
            subtitle = context.getString(R.string.onboarding_profile_ready_subtitle),
            buttonText = advance,
            bullets = listOf(
                context.getString(R.string.onboarding_profile_ready_bullet_1),
                context.getString(R.string.onboarding_profile_ready_bullet_2),
                context.getString(R.string.onboarding_profile_ready_bullet_3),
            )
        ),
        OnboardingStep.Illustration(
            image = R.drawable.icon_checkmark_circle,
            title = context.getString(R.string.onboarding_ready_title),
            subtitle = context.getString(R.string.onboarding_ready_subtitle),
            buttonText = context.getString(R.string.onboarding_ready_button),
        )
    )
}
