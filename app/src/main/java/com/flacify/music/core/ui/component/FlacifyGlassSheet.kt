package com.flacify.music.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.flacify.music.core.designsystem.theme.FlacifyTheme

/**
 * Flush Swiss editorial bottom drawer:
 * overrides Material 3's default 28dp rounded dome with sharp 0dp edges,
 * matte tonal surface, single 0.5dp top hairline divider, and whisper handle tick.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlacifyGlassSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = FlacifyTheme.shapes.none,
        containerColor = FlacifyTheme.colors.surface,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.64f),
        dragHandle = null
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(FlacifyTheme.colors.surface)
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(contentModifier)
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 1.5.dp)
                        .background(FlacifyTheme.colors.tertiaryText.copy(alpha = 0.6f))
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(18.dp))
                content()
            }
        }
    }
}

