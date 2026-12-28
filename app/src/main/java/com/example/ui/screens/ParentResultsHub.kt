package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.network.UserRole
import com.example.ui.theme.FamsTheme
import com.example.ui.viewmodel.GpaUiState
import com.example.ui.viewmodel.GpaViewModel
import com.example.ui.viewmodel.ResultsUiState
import com.example.ui.viewmodel.ResultsViewModel

/**
 * Grouped Results / GPA segmented switcher for Parent role, matching the mobile web shell.
 */
@Composable
fun ParentResultsHub(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    resultsState: ResultsUiState,
    resultsViewModel: ResultsViewModel,
    gpaState: GpaUiState,
    gpaViewModel: GpaViewModel,
) {
    val colors = FamsTheme.colors

    // When a PDF viewer is open, take full screen cleanly without the sub-tab bar.
    val hideSubBar = resultsState.pdfViewerState != null

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hideSubBar) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.tabTrack)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("Results", "GPA").forEachIndexed { idx, label ->
                        val active = idx == selectedSubTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .then(
                                    if (active) {
                                        Modifier
                                            .shadow(1.dp, RoundedCornerShape(8.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.activePill)
                                    } else {
                                        Modifier.clip(RoundedCornerShape(8.dp))
                                    },
                                )
                                .clickable { onSelectSubTab(idx) }
                                .testTag("parent_subtab_${label.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (active) colors.textPrimary else colors.textMuted,
                            )
                        }
                    }
                }
            }
        }

        if (selectedSubTab == 0) {
            ResultsScreen(
                role = UserRole.PARENT,
                uiState = resultsState,
                viewModel = resultsViewModel,
                modifier = Modifier.weight(1f),
            )
        } else {
            GpaScreen(
                role = UserRole.PARENT,
                uiState = gpaState,
                viewModel = gpaViewModel,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
