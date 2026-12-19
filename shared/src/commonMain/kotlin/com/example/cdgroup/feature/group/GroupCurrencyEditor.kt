package com.example.cdgroup.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.GroupCurrency
import com.example.cdgroup.feature.common.firstCurrencySymbol
import com.example.cdgroup.ui.components.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GroupCurrencyEditor(
    emoji: String,
    currencyName: String,
    onEmojiChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    enabled: Boolean = true,
    visible: Boolean = true
) {
    var emojiInput by remember(emoji) { mutableStateOf(TextFieldValue(emoji)) }
    val changeEmoji: (String) -> Unit = { onEmojiChange(firstCurrencySymbol(it)) }
    val changeName: (String) -> Unit = { onNameChange(it.take(GroupCurrency.nameMaxLength)) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().glassCard(20.dp, opacity = 0.55f).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(52.dp).background(Color(0xFFF1F5F9), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                PlatformTextField(
                    value = emoji, onValueChange = changeEmoji, label = "Символ валюты",
                    modifier = Modifier.fillMaxWidth(), showLabel = false,
                    enabled = enabled, visible = visible, selectAllOnFocus = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    appearance = NativeFieldAppearance.Emoji
                ) {
                    BasicTextField(
                        value = emojiInput,
                        onValueChange = { input ->
                            val symbol = firstCurrencySymbol(input.text)
                            emojiInput = if (symbol == input.text) input else TextFieldValue(symbol, TextRange(symbol.length))
                            onEmojiChange(symbol)
                        },
                        enabled = enabled,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Символ валюты" }.onFocusChanged {
                            if (it.isFocused) emojiInput = emojiInput.copy(selection = TextRange(0, emoji.length))
                        },
                        textStyle = TextStyle(color = GlassInk, fontSize = 26.sp, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(GlassAccent)
                    )
                }
            }
            PlatformTextField(
                value = currencyName, onValueChange = changeName, label = "Название валюты",
                placeholder = "Название валюты", modifier = Modifier.weight(1f),
                showLabel = false, enabled = enabled, visible = visible,
                maxLength = GroupCurrency.nameMaxLength, appearance = NativeFieldAppearance.Plain
            ) {
                BasicTextField(
                    value = currencyName, onValueChange = changeName, enabled = enabled,
                    singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Название валюты" },
                    textStyle = TextStyle(color = GlassInk, fontSize = 16.sp),
                    cursorBrush = SolidColor(GlassAccent),
                    decorationBox = { field ->
                        Box {
                            if (currencyName.isEmpty()) Text("Название валюты", color = GlassMuted, fontSize = 16.sp)
                            field()
                        }
                    }
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("🍩" to "Плюшки", "🪙" to "Монеты", "⭐" to "Звёзды", "💎" to "Кристаллы").forEach { (symbol, name) ->
                TextButton(
                    onClick = { onEmojiChange(symbol); onNameChange(name) }, enabled = enabled,
                    modifier = Modifier.glassCard(14.dp, opacity = 0.6f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) { Text("$symbol $name", color = GlassInk, fontSize = 12.sp) }
            }
        }
    }
}
