// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.BuildConfig
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.OperatorAiTerms
import net.whiteravens.dietapp.domain.ServerVersion
import net.whiteravens.dietapp.ui.common.ATTRIBUTION
import net.whiteravens.dietapp.ui.common.ATTRIBUTION_URL
import net.whiteravens.dietapp.ui.common.COPYRIGHT
import net.whiteravens.dietapp.ui.common.HOME_NAME
import net.whiteravens.dietapp.ui.common.HOME_URL
import net.whiteravens.dietapp.ui.common.LICENCE_URL
import net.whiteravens.dietapp.ui.common.PHOTO_CREDITS_URL
import net.whiteravens.dietapp.ui.common.PRIVACY_POLICY_URL
import net.whiteravens.dietapp.ui.common.SOURCE_URL
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.formatMoment
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppMark
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.NewerBuildCard
import net.whiteravens.dietapp.ui.components.OPEN_FOOD_FACTS
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.UpdateViewModel
import net.whiteravens.dietapp.ui.components.fillApart
import net.whiteravens.dietapp.ui.components.rememberWebPages
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title

/**
 * What the instance publishes of itself, which version of the application this is, and the legal
 * notices its licence and the additional term of NOTICE require: the attribution with the address
 * of the original source, the licence, the absence of any warranty and where the source is.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onLibraries: () -> Unit,
    viewModel: AboutViewModel = hiltViewModel(),
    update: UpdateViewModel = hiltViewModel(),
) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val version by viewModel.version.collectAsStateWithLifecycle()
    val pulled by viewModel.pulled.collectAsStateWithLifecycle()
    val reading by viewModel.reading.collectAsStateWithLifecycle()
    val web = rememberWebPages()
    // Read again on being shown again: the instance may have changed what it publishes.
    WhenShownAgain(viewModel::shownAgain)

    AppScreen(title = stringResource(R.string.about_title), onBack = onBack) {
        PullToRead(pulled, viewModel::pull) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(screenPadding()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                reading.readAt?.takeIf { reading.offline }?.let { readAt -> OfflineAsOf(readAt) }

                AppCard {
                    // First, what the screen is of, with a newer build where one is out; its mark as the launcher shows it.
                    Row(
                        modifier = Modifier.padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppMark(size = 40.dp)
                        Text(stringResource(R.string.about_app), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
                    }
                    Fact(stringResource(R.string.about_app_version), BuildConfig.VERSION_NAME)
                    Said(stringResource(R.string.about_api_checked, BuildConfig.API_VERSION))
                    if (update.hasChannel) NewestBuild(update)
                }

                AppCard {
                    Title(stringResource(R.string.about_instance))
                    Fact(
                        stringResource(R.string.about_server_version),
                        when (val v = version) {
                            ServerVersion.Checked -> BuildConfig.API_VERSION
                            is ServerVersion.Other -> v.server
                            ServerVersion.Unsupported, ServerVersion.Unknown -> stringResource(R.string.about_server_version_unknown)
                        },
                    )
                    rules?.let { r ->
                        Fact(stringResource(R.string.about_max_profiles), r.maxProfiles.toString())
                        r.maxRepeatsPerRecipe?.let { most ->
                            Fact(stringResource(R.string.about_max_repeats), pluralStringResource(R.plurals.about_max_repeats_times, most, most))
                        }
                        r.operatorAi?.let { terms -> OperatorAi(terms) }
                    }
                    Said(stringResource(R.string.about_operator), Modifier.padding(top = 12.dp))
                    val contact = rules?.operatorContact
                    if (contact != null) {
                        SelectionContainer { Text(contact, style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        Said(stringResource(R.string.about_operator_not_set))
                    }
                    rules?.supportUrl?.let { address ->
                        TextButton(onClick = { web.openOutside(address) }) { Text(stringResource(R.string.about_support)) }
                    }
                    TextButton(onClick = { web.openPublic("terms") }) { Text(stringResource(R.string.about_terms)) }
                }

                // What the phone keeps and what it sends out; the instance's own page says the rest, open to anyone.
                AppCard {
                    Title(stringResource(R.string.about_privacy))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Said(stringResource(R.string.about_privacy_permissions))
                        Said(stringResource(R.string.about_privacy_none))
                        Said(stringResource(R.string.about_privacy_session))
                        // A build that asks nowhere for a newer one, as the stores' build, which its store updates, says nothing of it.
                        if (update.hasChannel) Said(stringResource(R.string.about_privacy_updates))
                        Said(stringResource(R.string.about_privacy_unlock))
                    }
                    TextButton(onClick = { web.openOutside(PRIVACY_POLICY_URL) }) { Text(stringResource(R.string.about_privacy_policy)) }
                    TextButton(onClick = { web.openPublic("privacy") }) { Text(stringResource(R.string.about_privacy_page)) }
                }

                AppCard {
                    Title(stringResource(R.string.about_legal))
                    val links = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // The attribution, the address of the original source whole on a line of its own,
                        // and the copyright line, as NOTICE has them; White Ravens in the copyright line leads to its home page.
                        Said(stringResource(R.string.about_notice, ATTRIBUTION))
                        Address(ATTRIBUTION_URL) { web.openOutside(ATTRIBUTION_URL) }
                        Said(withHomeLinks(COPYRIGHT, links) { web.openOutside(HOME_URL) })
                        Said(stringResource(R.string.about_licence), Modifier.padding(top = 8.dp))
                        Said(stringResource(R.string.about_warranty))
                        Said(stringResource(R.string.about_changed))
                        Said(stringResource(R.string.about_problems))
                        Said(stringResource(R.string.about_products_source), Modifier.padding(top = 8.dp))
                    }
                    // The places the notices name, apart from them.
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    TextButton(onClick = { web.openOutside(OPEN_FOOD_FACTS) }) { Text(stringResource(R.string.about_products_link)) }
                    TextButton(onClick = { web.openOutside(LICENCE_URL) }) { Text(stringResource(R.string.about_licence_text)) }
                    TextButton(onClick = { web.openOutside("$SOURCE_URL/issues") }) { Text(stringResource(R.string.about_issues)) }
                    TextButton(onClick = { web.openOutside("$SOURCE_URL/security/policy") }) { Text(stringResource(R.string.about_security)) }
                    TextButton(onClick = { web.openOutside(SOURCE_URL) }) { Text(stringResource(R.string.about_source)) }
                    TextButton(onClick = onLibraries) { Text(stringResource(R.string.about_libraries)) }
                    TextButton(onClick = { web.openOutside(PHOTO_CREDITS_URL) }) { Text(stringResource(R.string.about_photos)) }
                }
            }
        }
    }
}

/**
 * When the application last asked for a newer build of itself, what it heard, and asking now. A newer one stands out
 * here as on the dashboard, with getting it beside asking again, one put off there too.
 */
@Composable
private fun NewestBuild(update: UpdateViewModel) {
    val on by update.on.collectAsStateWithLifecycle()
    val asked by update.asked.collectAsStateWithLifecycle()
    val latest by update.latest.collectAsStateWithLifecycle()
    val asking by update.asking.collectAsStateWithLifecycle()
    val last = asked
    val newer = latest?.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
    if (!on) {
        Said(stringResource(R.string.about_update_off), Modifier.padding(top = 8.dp))
        return
    }
    val heard = when {
        last == null -> stringResource(R.string.about_update_never)
        !last.answered -> stringResource(R.string.about_update_failed, formatMoment(last.at))
        newer != null -> stringResource(R.string.about_update_checked, formatMoment(last.at))
        else -> stringResource(R.string.about_update_latest, formatMoment(last.at))
    }
    if (newer != null) {
        NewerBuildCard(
            shown = newer,
            viewModel = update,
            other = stringResource(R.string.about_update_check_again),
            onOther = update::askNow,
            modifier = Modifier.padding(top = 12.dp),
            otherEnabled = !asking,
            note = heard,
        )
    } else {
        Said(heard, Modifier.padding(top = 8.dp))
        TextButton(onClick = update::askNow, enabled = !asking) { Text(stringResource(R.string.about_update_check)) }
    }
}

/** The text of each group of accounts the instance's AI may be for (`OperatorAiAccess`). */
internal val AI_ACCESS_TEXTS: Map<String, Int> = mapOf(
    "everyone" to R.string.about_ai_access_everyone,
    "confirmed" to R.string.about_ai_access_confirmed,
    "approved" to R.string.about_ai_access_approved,
)

/** The text of each choice of the endpoints the instance's AI may send its requests to (`AiDataPolicy`). */
internal val AI_POLICY_TEXTS: Map<String, Int> = mapOf(
    "no_training" to R.string.about_ai_policy_no_training,
    "no_retention" to R.string.about_ai_policy_no_retention,
    "any" to R.string.about_ai_policy_any,
)

/**
 * The terms of the instance's own AI, as the web's settings say them: whom it is for, how much it
 * may be asked and where its requests go. A group or a choice this version does not know is left
 * unsaid; a provider with no choice of endpoints has no line for it.
 */
@Composable
private fun OperatorAi(terms: OperatorAiTerms) {
    Text(stringResource(R.string.about_ai), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp).title())
    AI_ACCESS_TEXTS[terms.access]?.let { Said(stringResource(it)) }
    Said(pluralStringResource(R.plurals.about_ai_limits, terms.monthlyLimit, terms.monthlyLimit, terms.instanceMonthlyLimit))
    terms.dataPolicy?.let { policy -> AI_POLICY_TEXTS[policy]?.let { Said(stringResource(it)) } }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp).title())
}

/** A fact of the instance or of the application: what it is, and its value. */
@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).saidTogether(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Said(text: String, modifier: Modifier = Modifier) {
    Said(AnnotatedString(text), modifier)
}

@Composable
private fun Said(text: AnnotatedString, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

/**
 * An address in a block of its own, whole on one line: its letters as small as it takes, down to a
 * size still read. A tap opens it.
 */
@Composable
private fun Address(address: String, onOpen: () -> Unit) {
    Surface(onClick = onOpen, shape = MaterialTheme.shapes.small, color = fillApart(), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
            BasicText(
                address,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
            )
        }
    }
}

/** [text] with each "White Ravens" in it a link, drawn in [styles], that [onOpen] follows. */
internal fun withHomeLinks(text: String, styles: TextLinkStyles, onOpen: () -> Unit): AnnotatedString = buildAnnotatedString {
    append(text)
    var at = text.indexOf(HOME_NAME)
    while (at >= 0) {
        addLink(LinkAnnotation.Clickable(HOME_URL, styles) { onOpen() }, at, at + HOME_NAME.length)
        at = text.indexOf(HOME_NAME, at + HOME_NAME.length)
    }
}
