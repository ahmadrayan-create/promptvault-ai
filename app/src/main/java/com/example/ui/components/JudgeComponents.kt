package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.JudgeVerdict
import com.example.ui.theme.CardHairline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.LatencyFastBg
import com.example.ui.theme.LatencyFastFg
import com.example.ui.theme.LatencyMidBg
import com.example.ui.theme.LatencyMidFg
import com.example.ui.theme.LatencySlowBg
import com.example.ui.theme.LatencySlowFg
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.SubtleSurfaceTint
import java.util.Locale

/**
 * Distinct pill displaying the AI Judge score and verdict separately from the human rating.
 * Pairs semantic colors (#059669 / #D97706 / #DC2626) with an icon and explicit text verdict.
 */
@Composable
fun JudgeScoreBadge(
    score: Double,
    verdict: String?,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val resolvedVerdict = JudgeVerdict.fromRaw(verdict, score)
    val (bg, fg, icon) = when (resolvedVerdict) {
        JudgeVerdict.Pass -> Triple(LatencyFastBg, LatencyFastFg, Icons.Rounded.CheckCircle)
        JudgeVerdict.NeedsWork -> Triple(LatencyMidBg, LatencyMidFg, Icons.Rounded.WarningAmber)
        JudgeVerdict.Fail -> Triple(LatencySlowBg, LatencySlowFg, Icons.Rounded.ErrorOutline)
    }
    val scoreText = String.format(Locale.US, "%.1f", score)
    val label = if (compact) "Judge $scoreText" else "AI Judge $scoreText · ${resolvedVerdict.label}"
    val talkBackDesc = "AI Judge score $scoreText out of 5, verdict ${resolvedVerdict.label}"

    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.2f)),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = talkBackDesc
        },
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp),
            )
            Text(
                text = label,
                style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
            )
        }
    }
}

/**
 * Expandable AI Judge card for `TestBenchScreen`: shows score/verdict, latency, actionable
 * findings list, **Rate with AI Judge**, and **Enhance from Critique** triggers.
 */
@Composable
fun JudgeCritiqueCard(
    score: Double?,
    verdict: String?,
    critique: List<String>,
    latencyMs: Int?,
    modelUsed: String?,
    canRate: Boolean,
    isJudging: Boolean,
    isEnhancing: Boolean,
    isGuestMode: Boolean,
    isJudgeStale: Boolean = false,
    judgeStaleReason: String? = null,
    bindToTestFixture: Boolean = false,
    hasTestInput: Boolean = false,
    onBindToFixtureChange: (Boolean) -> Unit = {},
    onRateClick: () -> Unit,
    onEnhanceClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var findingsExpanded by remember(score, critique.size) { mutableStateOf(critique.isNotEmpty()) }

    FrostedBentoCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        cornerRadius = 24.dp,
        contentPadding = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IndigoSoftContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = IndigoPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Judge Rubric",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                )
                Text(
                    text = "Separate from your manual rating",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
            if (score != null) {
                JudgeScoreBadge(score = score, verdict = verdict, compact = true)
            }
        }

        if (isJudgeStale && !judgeStaleReason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LatencyMidBg, RoundedCornerShape(12.dp))
                    .padding(10.dp)
                    .testTag("judge_stale_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = LatencyMidFg,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = judgeStaleReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (score != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = critique.isNotEmpty()) { findingsExpanded = !findingsExpanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JudgeScoreBadge(score = score, verdict = verdict)
                if (latencyMs != null) {
                    Text(
                        text = "$latencyMs ms",
                        style = MonoBadgeStyle,
                        color = InkSecondary,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (critique.isNotEmpty()) {
                    IconButton(
                        onClick = { findingsExpanded = !findingsExpanded },
                        modifier = Modifier.testTag("toggle_judge_findings_button"),
                    ) {
                        Icon(
                            imageVector = if (findingsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = stringResource(
                                if (findingsExpanded) R.string.cd_collapse_findings else R.string.cd_expand_findings,
                            ),
                            tint = InkSecondary,
                        )
                    }
                }
            }

            modelUsed?.let { model ->
                Text(
                    text = "Judged by $model",
                    style = MonoBadgeStyle,
                    color = InkTertiary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            AnimatedVisibility(visible = findingsExpanded && critique.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .background(SubtleSurfaceTint, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                        .testTag("judge_findings_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Critical findings (${critique.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                    )
                    critique.forEachIndexed { idx, item ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = IndigoPrimary,
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        if (!isGuestMode) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onRateClick,
                    enabled = canRate && !isJudging && !isEnhancing,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (canRate && !isJudging && !isEnhancing) IndigoPrimary else CardHairline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("rate_with_ai_judge_button"),
                ) {
                    if (isJudging) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = IndigoPrimary,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.judging_in_progress), maxLines = 1)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FactCheck,
                            contentDescription = null,
                            tint = if (canRate && !isEnhancing) IndigoPrimary else InkTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (score != null) "Re-Judge" else stringResource(R.string.rate_with_ai_judge),
                            color = if (canRate && !isEnhancing) IndigoPrimary else InkTertiary,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (critique.isNotEmpty() && !isJudgeStale) {
                if (hasTestInput) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isJudging && !isEnhancing) {
                                onBindToFixtureChange(!bindToTestFixture)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("bind_to_fixture_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = bindToTestFixture,
                            onCheckedChange = onBindToFixtureChange,
                            enabled = !isJudging && !isEnhancing,
                            colors = CheckboxDefaults.colors(checkedColor = IndigoPrimary),
                            modifier = Modifier.testTag("bind_to_fixture_checkbox"),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.bind_to_test_fixture),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = if (bindToTestFixture) {
                                    "Allows specializing wording to this test input."
                                } else {
                                    "Off (default): keeps template general with {{placeholders}}."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onEnhanceClick,
                    enabled = !isJudging && !isEnhancing,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = InkPrimary,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("enhance_from_critique_button"),
                ) {
                    if (isEnhancing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.enhancing_in_progress))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.enhance_from_critique))
                    }
                }
            }
        }
    }
}

/**
 * Shown in `PromptFormScreen` when opened from a critique-driven enhancement draft,
 * explaining which findings were addressed and confirming the original prompt is preserved.
 */
@Composable
fun EnhancementSummaryCard(
    sourceTitle: String,
    addressedFindings: List<String>,
    bindToTestFixture: Boolean = false,
    autoParameterizedTerms: List<String> = emptyList(),
    droppedVariables: List<String> = emptyList(),
    variableRenames: List<String> = emptyList(),
    modifier: Modifier = Modifier,
) {
    FrostedBentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("enhancement_summary_card"),
        cornerRadius = 22.dp,
        borderColor = IndigoPrimary.copy(alpha = 0.35f),
        contentPadding = 16.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = IndigoPrimary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "New Version Draft from Critique",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                )
                Text(
                    text = "Original \"$sourceTitle\" stays untouched until you delete it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
            Surface(
                shape = CircleShape,
                color = if (bindToTestFixture) LatencyMidBg else IndigoSoftContainer,
            ) {
                Text(
                    text = if (bindToTestFixture) "Fixture" else "General",
                    style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = if (bindToTestFixture) LatencyMidFg else IndigoPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        if (autoParameterizedTerms.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IndigoSoftContainer, RoundedCornerShape(12.dp))
                    .padding(10.dp)
                    .testTag("defitted_terms_box"),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "Auto-generalized test fixture terms",
                    style = MaterialTheme.typography.labelMedium,
                    color = IndigoPrimary,
                )
                autoParameterizedTerms.forEach { change ->
                    Text(
                        text = "• $change",
                        style = MonoBadgeStyle,
                        color = InkPrimary,
                    )
                }
            }
        }
        if (droppedVariables.isNotEmpty() || variableRenames.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LatencyMidBg, RoundedCornerShape(12.dp))
                    .padding(10.dp)
                    .testTag("variable_audit_box"),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "Placeholder audit",
                    style = MaterialTheme.typography.labelMedium,
                    color = LatencyMidFg,
                )
                variableRenames.forEach { rename ->
                    Text(text = "• Renamed: $rename", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                }
                if (droppedVariables.isNotEmpty()) {
                    Text(
                        text = "• Removed from draft: ${droppedVariables.joinToString(", ") { "{{$it}}" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkPrimary,
                    )
                }
            }
        }
        if (addressedFindings.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubtleSurfaceTint, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Critique points addressed",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary,
                )
                addressedFindings.forEachIndexed { idx, point ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${idx + 1}.",
                            style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = IndigoPrimary,
                        )
                        Text(
                            text = point,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
