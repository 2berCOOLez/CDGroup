package com.example.cdgroup.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.HtmlElementView
import com.example.cdgroup.ui.theme.LocalAppColors
import com.example.cdgroup.ui.navigation.LocalScreenActive
import kotlinx.browser.document
import org.w3c.dom.HTMLDivElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.HTMLTextAreaElement
import org.w3c.dom.events.KeyboardEvent

internal actual class PlatformTextFieldFocusRequester actual constructor() {
    internal var element: HTMLElement? = null

    actual fun requestFocus() {
        element?.focus()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun PlatformTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier,
    placeholder: String,
    enabled: Boolean,
    visible: Boolean,
    singleLine: Boolean,
    minLines: Int,
    maxLength: Int?,
    keyboardOptions: KeyboardOptions,
    autocomplete: String,
    prefix: String,
    showLabel: Boolean,
    placeholderColor: Color?,
    isError: Boolean,
    supportingText: String?,
    onSubmit: (() -> Unit)?,
    selectAllOnFocus: Boolean,
    appearance: NativeFieldAppearance,
    focusRequester: PlatformTextFieldFocusRequester?,
    onFocusChanged: ((Boolean) -> Unit)?,
    fallback: @Composable () -> Unit
) {
    val dark = LocalAppColors.current.isDark
    val change = rememberUpdatedState(onValueChange)
    val submit = rememberUpdatedState(onSubmit)
    val selectAll = rememberUpdatedState(selectAllOnFocus)
    val focusChanged = rememberUpdatedState(onFocusChanged)
    val active = LocalScreenActive.current && visible
    var composing by remember { mutableStateOf(false) }
    var inputRevision by remember { mutableIntStateOf(0) }
    var submitRequests by remember { mutableIntStateOf(0) }
    DisposableEffect(focusRequester) {
        onDispose { focusRequester?.element = null }
    }
    // A user can press Enter immediately after pasting. Let the input's state
    // reach the caller before invoking its latest submit/validation callback.
    LaunchedEffect(submitRequests) {
        if (submitRequests > 0 && active && enabled) submit.value?.invoke()
    }
    // Reconcile edits in Compose's recomposition, after the caller has accepted
    // or rejected them. Observing the revision inside HtmlElementView.update
    // would briefly restore its old value and move the caret during fast typing.
    val modelEdit = value to inputRevision
    val compositionActive = composing
    val outlined = appearance == NativeFieldAppearance.Outlined
    val number = appearance == NativeFieldAppearance.Number
    val emoji = appearance == NativeFieldAppearance.Emoji
    val time = appearance == NativeFieldAppearance.Time
    val height = when {
        time -> 58.dp
        number || emoji -> 52.dp
        !outlined && singleLine -> 28.dp
        singleLine -> 56.dp
        else -> (32 + 22 * minLines.coerceAtLeast(2)).dp
    }
    Column(modifier) {
        if (showLabel) {
            Text(label, color = GlassMuted, fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 5.dp))
        }
        // The interop wrapper can intercept taps even when its HTML field is hidden.
        if (!active) Spacer(Modifier.height(height))
        // The visible HTML control receives the tap itself. Leave touch, selection,
        // clipboard and context-menu events to the browser, including on iPhone.
        HtmlElementView(
            modifier = if (active) Modifier.fillMaxWidth().height(height) else Modifier.size(0.dp),
            factory = {
                (document.createElement("div") as HTMLDivElement).apply {
                    style.cssText = """
                        box-sizing: border-box; position: relative; display: flex;
                        width: 100%; height: 100%; border-radius: 16px;
                    """.trimIndent()
                    val placeholderStyle = document.createElement("style")
                    placeholderStyle.textContent = ".cdgroup-native-input::placeholder { color: var(--field-placeholder); opacity: 1; }"
                    appendChild(placeholderStyle)
                    val prefixElement = document.createElement("span") as HTMLElement
                    prefixElement.setAttribute("aria-hidden", "true")
                    prefixElement.style.cssText = """
                        position: absolute; left: 16px; top: 50%; transform: translateY(-50%);
                        pointer-events: none; color: #1c211e; font: 16px system-ui, sans-serif;
                    """.trimIndent()
                    appendChild(prefixElement)
                    val control: HTMLElement = if (singleLine) {
                        document.createElement("input") as HTMLInputElement
                    } else {
                        (document.createElement("textarea") as HTMLTextAreaElement).apply { rows = minLines }
                    }
                    control.className = "cdgroup-native-input"
                    control.style.cssText = """
                        box-sizing: border-box; flex: 1; min-width: 0; width: 100%; height: 100%;
                        border: 0; outline: none; border-radius: 15px; background: transparent;
                        font: 16px/22px system-ui, sans-serif; resize: none;
                        -webkit-user-select: text; user-select: text; touch-action: auto;
                        -webkit-touch-callout: default;
                    """.trimIndent()
                    control.addEventListener("compositionstart", { composing = true })
                    control.addEventListener("compositionend", {
                        composing = false
                        change.value(control.textValue)
                        inputRevision++
                    })
                    control.addEventListener("input", {
                        if (!composing) {
                            change.value(control.textValue)
                            // Reconcile even if validation rejected the edit without
                            // changing Compose state (e.g. an overflowing integer).
                            inputRevision++
                        }
                    })
                    control.addEventListener("focus", {
                        if (outlined) style.borderColor = if (getAttribute("data-error") == "true") "#a4262c" else getAttribute("data-focus-border") ?: "#5067c7"
                        if (selectAll.value) control.selectText()
                        focusChanged.value?.invoke(true)
                    })
                    control.addEventListener("blur", {
                        if (outlined) style.borderColor = if (getAttribute("data-error") == "true") "#a4262c" else getAttribute("data-idle-border") ?: "#7d8ca8"
                        focusChanged.value?.invoke(false)
                    })
                    control.addEventListener("keydown", { event ->
                        val key = event as KeyboardEvent
                        if (key.key == "Enter" && !composing && key.asDynamic().isComposing != true && singleLine) {
                            key.preventDefault()
                            if (!key.repeat) {
                                control.blur()
                                if (submit.value != null) submitRequests++
                            }
                        }
                    })
                    appendChild(control)
                }
            },
            update = { container ->
                val control = container.querySelector("input, textarea") as HTMLElement
                focusRequester?.element = control
                val keyboardType = keyboardOptions.keyboardType
                if (control is HTMLInputElement) {
                    val type = when (keyboardType) {
                        KeyboardType.Password, KeyboardType.NumberPassword -> "password"
                        KeyboardType.Email -> "email"
                        KeyboardType.Phone -> "tel"
                        KeyboardType.Uri -> "url"
                        else -> if (keyboardOptions.imeAction == ImeAction.Search) "search" else "text"
                    }
                    if (control.type != type) control.type = type
                    control.disabled = !active || !enabled
                } else if (control is HTMLTextAreaElement) {
                    control.disabled = !active || !enabled
                }
                control.setAttribute("inputmode", when (keyboardType) {
                    KeyboardType.Number, KeyboardType.NumberPassword -> "numeric"
                    KeyboardType.Decimal -> "decimal"
                    KeyboardType.Email -> "email"
                    KeyboardType.Phone -> "tel"
                    KeyboardType.Uri -> "url"
                    else -> "text"
                })
                control.setAttribute("enterkeyhint", when (keyboardOptions.imeAction) {
                    ImeAction.Search -> "search"
                    ImeAction.Go -> "go"
                    ImeAction.Next -> "next"
                    ImeAction.Send -> "send"
                    else -> if (singleLine) "done" else "enter"
                })
                control.setAttribute("autocapitalize", when (keyboardOptions.capitalization) {
                    KeyboardCapitalization.Characters -> "characters"
                    KeyboardCapitalization.Words -> "words"
                    KeyboardCapitalization.Sentences -> "sentences"
                    else -> "none"
                })
                control.setAttribute("autocorrect", if (keyboardOptions.autoCorrectEnabled == false) "off" else "on")
                control.setAttribute("spellcheck", (keyboardOptions.autoCorrectEnabled != false).toString())
                control.setAttribute("autocomplete", autocomplete)
                control.setAttribute("aria-label", label)
                control.setAttribute("placeholder", placeholder)
                control.setAttribute("aria-invalid", isError.toString())
                if (maxLength != null) control.setAttribute("maxlength", maxLength.toString())
                else control.removeAttribute("maxlength")
                val prefixElement = container.querySelector("span") as HTMLElement
                prefixElement.textContent = prefix
                prefixElement.style.display = if (prefix.isEmpty()) "none" else "block"
                control.style.padding = if (outlined) "16px" else "0"
                if (prefix.isNotEmpty()) control.style.paddingLeft = "34px"
                prefixElement.style.color = if (dark) "#f8fafc" else "#1c211e"
                val placeholderTint = placeholderColor?.let {
                    "rgba(${it.red * 255}, ${it.green * 255}, ${it.blue * 255}, ${it.alpha})"
                } ?: if (dark) "#94a3b8" else "#757575"
                control.style.setProperty("--field-placeholder", placeholderTint)
                control.style.setProperty("color-scheme", if (dark) "dark" else "light")
                control.style.color = if (dark) "#f8fafc" else if (number || time) "#0f172a" else "#1c211e"
                control.style.setProperty("caret-color", if (dark) "#3b82f6" else if (time) "#2563eb" else if (number) "#234bd9" else "#5067c7")
                control.style.fontSize = when {
                    emoji -> "26px"
                    number -> "36px"
                    time -> "28px"
                    else -> "16px"
                }
                control.style.lineHeight = "${if (number || emoji || time) height.value.toInt() else 22}px"
                control.style.fontWeight = if (number || time) "700" else "400"
                control.style.textAlign = if (number || emoji || time) "center" else "start"
                control.style.setProperty("font-variant-numeric", if (number || time) "tabular-nums" else "normal")
                container.setAttribute("data-error", isError.toString())
                val focusBorder = if (dark) "rgba(255,255,255,.14)" else "#5067c7"
                val idleBorder = if (dark) "rgba(255,255,255,.14)" else "#7d8ca8"
                container.setAttribute("data-focus-border", focusBorder)
                container.setAttribute("data-idle-border", idleBorder)
                container.style.border = if (outlined) "1px solid " + when {
                    isError -> "#a4262c"
                    document.activeElement == control -> focusBorder
                    else -> idleBorder
                } else "0"
                container.style.backgroundColor = if (outlined) { if (dark) "rgba(255,255,255,.07)" else "rgba(255,255,255,.60)" } else "transparent"
                container.style.opacity = if (enabled) "1" else ".6"
                container.style.visibility = if (active) "visible" else "hidden"
                if (!active || !enabled) control.blur()
                if (!compositionActive && control.textValue != modelEdit.first) control.replaceText(modelEdit.first)
            }
        )
        if (supportingText != null) {
            Text(supportingText, color = if (isError) Color(0xFFA4262C) else GlassMuted, fontSize = 12.sp,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp))
        }
    }
}

private var HTMLElement.textValue: String
    get() = when (this) {
        is HTMLInputElement -> value
        is HTMLTextAreaElement -> value
        else -> error("Expected a text control")
    }
    set(text) {
        when (this) {
            is HTMLInputElement -> value = text
            is HTMLTextAreaElement -> value = text
        }
    }

private fun HTMLElement.selectText() {
    when (this) {
        is HTMLInputElement -> select()
        is HTMLTextAreaElement -> select()
    }
}

private fun HTMLElement.replaceText(text: String) {
    val start = when (this) {
        is HTMLInputElement -> selectionStart
        is HTMLTextAreaElement -> selectionStart
        else -> null
    }
    val end = when (this) {
        is HTMLInputElement -> selectionEnd
        is HTMLTextAreaElement -> selectionEnd
        else -> null
    }
    textValue = text
    if (document.activeElement == this && start != null && end != null) {
        when (this) {
            is HTMLInputElement -> setSelectionRange(start, end)
            is HTMLTextAreaElement -> setSelectionRange(start, end)
        }
    }
}
