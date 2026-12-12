package com.example.cdgroup.feature.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.student.HomeworkArchiveEmptyState
import com.example.cdgroup.feature.student.HomeworkCard
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassBackButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted

@Composable
internal fun TeacherHomeworkArchiveScreen(
    groupName: String,
    state: TeacherHomeworkState,
    onBack: () -> Unit,
    onLoadMore: () -> Unit
) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassBackButton("К группе", onBack)
                Column(Modifier.weight(1f)) {
                    Text("Архив заданий", color = GlassInk, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(groupName, color = GlassMuted, fontSize = 14.sp)
                }
            }
            if (state.archiveLoaded && state.archive.isEmpty() && !state.archiveLoading && !state.archiveError) {
                Box(
                    Modifier.fillMaxWidth().weight(1f).padding(20.dp),
                    contentAlignment = Alignment.Center
                ) { HomeworkArchiveEmptyState() }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.archive, key = { it.assignment.messageId }) { entry ->
                        HomeworkCard(entry.assignment, postedAt = entry.postedAt, compactDiscord = true)
                    }
                    item(key = "archive-status") {
                        when {
                            state.archiveLoading -> CircularProgressIndicator(color = GlassAccent)
                            state.archiveError -> TextButton(onClick = onLoadMore) {
                                Text("Не удалось загрузить архив. Повторить", color = GlassAccent)
                            }
                            state.archiveHasMore -> TextButton(onClick = onLoadMore) {
                                Text("Показать ещё", color = GlassAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}
