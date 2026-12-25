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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.IdeaSynthesisPolicy
import com.example.data.model.SynthesisOutputFormat
import com.example.data.model.SynthesisPersona
import com.example.ui.theme.CardHairline
import com.example.ui.theme.FrostedCardWhite
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.LatencyMidBg
import com.example.ui.theme.LatencyMidFg
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnIndigoSoft
import com.example.ui.theme.SolidCardWhite
import com.example.ui.theme.SubtleSurfaceTint

/**
 * Collapsible **"Draft from Idea"** bento card for `PromptFormScreen`.
 * Lets users enter rough notes with optional target-persona and output-format chips and
 * generate an editable prompt draft (live Gemini when signed in, deterministic local builder
 * in Guest Mode or on fallback). Never auto-submits or overwrites existing records.
 */
@Composable
fun DraftFromIdeaCard(
    ideaText: String,
    selectedPersona: SynthesisPersona?,
    selectedOutputFormat: SynthesisOutputFormat?,
    isExpanded: Boolean,
    isSynthesizing: Boolean,
    isSaving: Boolean,
    isGuestMode: Boolean,
    errorMessage: String?,
    errorRequiresReauth: Boolean,
    onToggleExpanded: () -> Unit,
    onIdeaTextChange: (String) -> Unit,
    onTogglePersona: (SynthesisPersona) -> Unit,
    onToggleOutputFormat: (SynthesisOutputFormat) -> Unit,
    onGenerateClick: () -> Unit,
    onSignInRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canGenerate = ideaText.trim().isNotEmpty() && !isSynthesizing && !isSaving

    FrostedBentoCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("draft_from_idea_card"),
        cornerRadius = 24.dp,
        borderColor = IndigoPrimary.copy(alpha = if (isExpanded) 0.35f else 0.18f),
        contentPadding = 16.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = !isSynthesizing) { onToggleExpanded() }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(IndigoSoftContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = IndigoPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.draft_from_idea),
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                    )
                    if (isGuestMode) {
                        Surface(
                            shape = CircleShape,
                            color = SubtleSurfaceTint,
                            border = BorderStroke(1.dp, CardHairline),
                        ) {
                            Text(
                                text = "Local",
                                style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = InkSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.draft_from_idea_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
            IconButton(
                onClick = onToggleExpanded,
                enabled = !isSynthesizing,
                modifier = Modifier.testTag("toggle_idea_drafter_button"),
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(R.string.cd_toggle_idea_drafter),
                    tint = InkSecondary,
                )
            }
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = ideaText,
                    onValueChange = onIdeaTextChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("idea_raw_input"),
                    placeholder = {
                        Text(
                            text = "e.g., Review {{kotlin_diff}} for coroutine leaks and return strict JSON findings…",
                            color = InkTertiary,
                        )
                    },
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Supports {{variable}} placeholders")
                            Text("${ideaText.trim().length}/${IdeaSynthesisPolicy.MAX_IDEA_LEN}")
                        }
                    },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isSynthesizing && !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SolidCardWhite,
                        unfocusedContainerColor = SolidCardWhite.copy(alpha = 0.85f),
                        focusedBorderColor = IndigoPrimary,
                        unfocusedBorderColor = CardHairline,
                    ),
                )

                // Optional Target Persona chips with scroll fade affordance
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Target persona (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                    )
                    ScrollFadedChipRow(
                        items = SynthesisPersona.entries,
                        keyProvider = { it.name },
                    ) { persona ->
                        val selected = selectedPersona == persona
                        FilterChip(
                            selected = selected,
                            onClick = { onTogglePersona(persona) },
                            enabled = !isSynthesizing && !isSaving,
                            label = { Text(persona.label, maxLines = 1) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IndigoSoftContainer,
                                selectedLabelColor = OnIndigoSoft,
                                containerColor = SolidCardWhite.copy(alpha = 0.85f),
                                labelColor = InkSecondary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !isSynthesizing && !isSaving,
                                selected = selected,
                                borderColor = CardHairline,
                                selectedBorderColor = IndigoPrimary.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("idea_persona_${persona.name.lowercase()}"),
                        )
                    }
                }

                // Optional Output Format chips with scroll fade affordance
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Output format (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                    )
                    ScrollFadedChipRow(
                        items = SynthesisOutputFormat.entries,
                        keyProvider = { it.name },
                    ) { format ->
                        val selected = selectedOutputFormat == format
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleOutputFormat(format) },
                            enabled = !isSynthesizing && !isSaving,
                            label = { Text(format.label, maxLines = 1) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IndigoSoftContainer,
                                selectedLabelColor = OnIndigoSoft,
                                containerColor = SolidCardWhite.copy(alpha = 0.85f),
                                labelColor = InkSecondary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !isSynthesizing && !isSaving,
                                selected = selected,
                                borderColor = CardHairline,
                                selectedBorderColor = IndigoPrimary.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("idea_format_${format.name.lowercase()}"),
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("idea_synthesis_error_banner"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            if (errorRequiresReauth) {
                                OutlinedButton(
                                    onClick = onSignInRequested,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("idea_error_reauth_button"),
                                ) {
                                    Text("Sign in again", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onGenerateClick,
                    enabled = canGenerate,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IndigoPrimary,
                        contentColor = Color.White,
                        disabledContainerColor = IndigoPrimary.copy(alpha = 0.12f),
                        disabledContentColor = InkSecondary.copy(alpha = 0.72f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_prompt_button"),
                ) {
                    if (isSynthesizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.generating_prompt))
                    } else {
                        Icon(
                            imageVector = if (isGuestMode) Icons.Rounded.OfflineBolt else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isGuestMode) R.string.generate_local_draft else R.string.generate_prompt,
                            ),
                        )
                    }
                }

                if (isGuestMode) {
                    OutlinedButton(
                        onClick = onSignInRequested,
                        enabled = !isSynthesizing && !isSaving,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, CardHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("idea_guest_sign_in_button"),
                    ) {
                        Text(
                            text = "Sign in with Google for live Gemini synthesis",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline strip shown after synthesizing a draft from an idea: displays the provenance badge
 * (Gemini model vs. local deterministic fallback), detected `{{variables}}`, and explicit
 * assumptions made while filling in ambiguities.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SynthesisInsightsStrip(
    sourceModel: String?,
    isLocalFallback: Boolean,
    assumptions: List<String>,
    detectedVariables: List<String>,
    modifier: Modifier = Modifier,
) {
    if (assumptions.isEmpty() && sourceModel == null) return

    FrostedBentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("synthesis_insights_strip"),
        cornerRadius = 20.dp,
        borderColor = if (isLocalFallback) LatencyMidFg.copy(alpha = 0.35f) else IndigoPrimary.copy(alpha = 0.25f),
        contentPadding = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isLocalFallback) Icons.Rounded.OfflineBolt else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (isLocalFallback) LatencyMidFg else IndigoPrimary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (isLocalFallback) {
                    "Local draft ready — review before saving"
                } else {
                    "Draft synthesized — review before saving"
                },
                style = MaterialTheme.typography.labelLarge,
                color = InkPrimary,
                modifier = Modifier.weight(1f),
            )
            sourceModel?.let { model ->
                Surface(
                    shape = CircleShape,
                    color = if (isLocalFallback) LatencyMidBg else IndigoSoftContainer,
                ) {
                    Text(
                        text = if (isLocalFallback) "local" else model,
                        style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isLocalFallback) LatencyMidFg else OnIndigoSoft,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        if (detectedVariables.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                detectedVariables.forEach { variable ->
                    VariableTokenChip(name = variable)
                }
            }
        }

        if (assumptions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubtleSurfaceTint, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = IndigoPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Assumptions made",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary,
                    )
                }
                assumptions.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
        }
    }
}

/**
 * Compact live preview rendered below the Prompt Body field showing extracted `{{variable}}`
 * chips and non-blocking completeness hints (missing format or edge-case rules).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceholderPreviewStrip(
    detectedVariables: List<String>,
    completenessHints: List<String>,
    modifier: Modifier = Modifier,
) {
    if (detectedVariables.isEmpty() && completenessHints.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("placeholder_preview_strip"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (detectedVariables.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DataObject,
                    contentDescription = null,
                    tint = IndigoPrimary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Detected placeholders",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                detectedVariables.forEach { variable ->
                    VariableTokenChip(name = variable)
                }
            }
        }

        if (completenessHints.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LatencyMidBg, RoundedCornerShape(12.dp))
                    .padding(10.dp)
                    .testTag("completeness_hints_box"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = LatencyMidFg,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "Optional completeness hints",
                        style = MaterialTheme.typography.labelMedium,
                        color = LatencyMidFg,
                    )
                }
                completenessHints.forEach { hint ->
                    Text(
                        text = "• $hint",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun VariableTokenChip(
    name: String,
    modifier: Modifier = Modifier,
) {
    val label = "{{$name}}"
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IndigoSoftContainer,
        border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.2f)),
        modifier = modifier.semantics {
            contentDescription = "Template variable $name"
        },
    ) {
        Text(
            text = label,
            style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
            color = OnIndigoSoft,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun <T> ScrollFadedChipRow(
    items: List<T>,
    keyProvider: (T) -> Any,
    modifier: Modifier = Modifier,
    chipContent: @Composable (T) -> Unit,
) {
    val listState = rememberLazyListState()
    val fadeColor = FrostedCardWhite

    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = items, key = keyProvider) { item ->
                chipContent(item)
            }
        }
        if (listState.canScrollBackward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(fadeColor, Color.Transparent),
                        ),
                    ),
            )
        }
        if (listState.canScrollForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(42.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, fadeColor),
                        ),
                    ),
            )
        }
    }
}
