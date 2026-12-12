package com.example.cdgroup.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun RoleBadge(isTeacher: Boolean) {
    if (isTeacher) {
        Box(
            Modifier.clip(CircleShape).background(Color(0xFFE9EEFF))
                .padding(horizontal = 9.dp, vertical = 3.dp)
        ) {
            Text(
                "УЧИТЕЛЬ", color = Color(0xFF1849ED), fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp
            )
        }
    } else {
        Text(
            "УЧЕНИК", color = Color(0xFF176453), fontSize = 10.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.background(Color(0xFFE4FBF3), CircleShape)
                .padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
