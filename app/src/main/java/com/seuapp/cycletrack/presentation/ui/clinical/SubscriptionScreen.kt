package com.seuapp.cycletrack.presentation.ui.clinical

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seuapp.cycletrack.R
import com.seuapp.cycletrack.billing.BillingManager
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackColors
import com.seuapp.cycletrack.presentation.ui.theme.CycleTrackDimens
import com.seuapp.cycletrack.presentation.viewmodel.SubscriptionViewModel

private val proBenefitsRes = listOf(
    R.string.subscription_benefit_pdf,
    R.string.subscription_benefit_csv,
    R.string.subscription_benefit_periods,
    R.string.subscription_benefit_ad_free,
)

@Composable
fun SubscriptionScreen(
    onBack: () -> Unit = {},
    viewModel: SubscriptionViewModel = hiltViewModel(),
) {
    val colors = CycleTrackColors()
    val context = LocalContext.current
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val priceText by viewModel.priceText.collectAsStateWithLifecycle()
    val purchaseEvent by viewModel.purchaseEvent.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            horizontal = CycleTrackDimens.spacingMd,
            vertical = CycleTrackDimens.spacingLg,
        ),
        verticalArrangement = Arrangement.spacedBy(CycleTrackDimens.spacingMd),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = stringResource(R.string.subscription_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_cycletrack),
                    contentDescription = null,
                    modifier = Modifier.size(CycleTrackDimens.avatarXl),
                )
                Spacer(Modifier.height(CycleTrackDimens.spacingSm))
                Text(
                    text = stringResource(R.string.subscription_pitch),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(CycleTrackDimens.spacingMd)) {
                    proBenefitsRes.forEach { benefitRes ->
                        Row(
                            modifier = Modifier.padding(vertical = CycleTrackDimens.spacingXs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary)
                            Spacer(Modifier.width(CycleTrackDimens.spacingSm))
                            Text(stringResource(benefitRes), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (isPro) {
            item {
                Card(
                    shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                    colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer),
                ) {
                    Text(
                        text = stringResource(R.string.subscription_already_pro),
                        modifier = Modifier.padding(CycleTrackDimens.spacingMd),
                        color = colors.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        } else {
            item {
                Button(
                    onClick = {
                        viewModel.consumePurchaseEvent()
                        (context as? android.app.Activity)?.let { viewModel.subscribe(it) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(CycleTrackDimens.radiusMd),
                ) {
                    Text(
                        text = priceText?.let { stringResource(R.string.subscription_subscribe_for, it) }
                            ?: stringResource(R.string.subscription_subscribe),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Achado B05 da auditoria: estados intermediários/erro de compra agora são
            // visíveis em vez de descartados silenciosamente.
            purchaseEvent?.let { event ->
                item {
                    Text(
                        text = stringResource(
                            when (event) {
                                BillingManager.PurchaseEvent.ALREADY_OWNED -> R.string.subscription_already_owned
                                BillingManager.PurchaseEvent.PENDING -> R.string.subscription_pending
                                BillingManager.PurchaseEvent.SERVICE_UNAVAILABLE -> R.string.subscription_service_unavailable
                                BillingManager.PurchaseEvent.ERROR -> R.string.subscription_purchase_error
                            },
                        ),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.subscription_billing_notice),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (com.seuapp.cycletrack.BuildConfig.DEBUG) {
                item {
                    TextButton(onClick = { viewModel.debugGrantPro() }) {
                        Text(stringResource(R.string.subscription_debug_unlock))
                    }
                }
            }
        }
    }
}
