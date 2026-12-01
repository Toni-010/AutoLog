
package com.example.autolog.ui.screens

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// ========================================
// Цветовая палитра справки AutoLog
// ========================================

// Основной тёмный фон.
private val HelpBackground = Color(0xFF141414)

// Фон информационных карточек.
private val HelpCardBackground = Color(0xFF242424)

// Основной цвет текста.
private val HelpTextColor = Color(0xFFE8E8E8)

// Второстепенный текст.
private val HelpSecondaryText = Color(0xFFBDBDBD)

// Основной оранжевый цвет.
private val HelpOrange = Color(0xFFFF9633)

// Цвет подзаголовков.
private val HelpYellow = Color(0xFFFFC266)

// Разделители.
private val HelpDividerColor = Color(0xFF383838)

/**
 * Форматирование текста справки.
 *
 * Поддерживается выделение **жирным**.
 */
private fun formatHelpText(
    source: String
): AnnotatedString {

    val regex = Regex("\\*\\*(.+?)\\*\\*")

    return buildAnnotatedString {

        var lastPosition = 0

        regex.findAll(source).forEach { match ->

            append(
                source.substring(
                    lastPosition,
                    match.range.first
                )
            )

            pushStyle(
                SpanStyle(
                    fontWeight = FontWeight.Bold
                )
            )

            append(match.groupValues[1])

            pop()

            lastPosition = match.range.last + 1
        }

        append(
            source.substring(lastPosition)
        )
    }
}

/**
 * Экран встроенной справки AutoLog.
 *
 * Руководство находится в:
 * app/src/main/assets/help.md
 *
 * Работает без подключения к интернету.
 */
@Composable
fun HelpScreen(
    onBack: () -> Unit
) {

    val context = LocalContext.current

    // ========================================
    // Чтение файла Markdown
    // ========================================

    val helpResult = remember(context) {

        runCatching {

            context.assets
                .open("help.md")
                .bufferedReader(Charsets.UTF_8)
                .use { reader ->
                    reader.readText()
                }
        }
    }

    val helpText = helpResult.getOrNull()

    val lines = remember(helpText) {

        helpText
            ?.lines()
            ?: emptyList()
    }

    // Системная кнопка назад.
    BackHandler {
        onBack()
    }

    // ========================================
    // Основной контейнер
    // ========================================

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HelpBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {

        // ====================================
        // Верхняя панель
        // ====================================

        TextButton(
            onClick = onBack,
            modifier = Modifier.padding(
                start = 8.dp,
                top = 4.dp
            ),

            colors = ButtonDefaults.textButtonColors(
                contentColor = HelpOrange
            )
        ) {

            Text("← Назад")
        }

        Text(
            text = "Справка AutoLog",

            style =
                MaterialTheme.typography.headlineMedium,

            fontWeight = FontWeight.Bold,

            color = HelpTextColor,

            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                bottom = 12.dp
            )
        )

        HorizontalDivider(
            color = HelpDividerColor
        )

        // ====================================
        // Ошибка чтения файла
        // ====================================

        if (helpText == null) {

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),

                shape = RoundedCornerShape(16.dp),

                colors = CardDefaults.cardColors(
                    containerColor = HelpCardBackground
                )
            ) {

                Column(
                    modifier = Modifier.padding(16.dp),

                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    Text(
                        text = "Не удалось открыть справку",

                        style =
                            MaterialTheme.typography.titleMedium,

                        color = HelpOrange
                    )

                    Text(
                        text = "Проверьте наличие файла " +
                                "app/src/main/assets/help.md",

                        style =
                            MaterialTheme.typography.bodyMedium,

                        color = HelpTextColor
                    )
                }
            }

        } else {

            // ====================================
            // Отображение Markdown
            // ====================================

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(HelpBackground),

                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 40.dp
                ),

                verticalArrangement =
                    Arrangement.spacedBy(6.dp)
            ) {

                itemsIndexed(lines) { _, rawLine ->

                    val line = rawLine.trim()

                    when {

                        // ========================
                        // Пустая строка
                        // ========================

                        line.isEmpty() -> {

                            Spacer(
                                modifier =
                                    Modifier.height(6.dp)
                            )
                        }

                        // ========================
                        // Главный заголовок
                        // # Заголовок
                        // ========================

                        line.startsWith("# ") -> {

                            Text(
                                text = formatHelpText(
                                    line.removePrefix("# ")
                                ),

                                style =
                                    MaterialTheme.typography
                                        .headlineSmall,

                                fontWeight = FontWeight.Bold,

                                color = HelpOrange,

                                modifier = Modifier.padding(
                                    top = 8.dp,
                                    bottom = 8.dp
                                )
                            )
                        }

                        // ========================
                        // Заголовок раздела
                        // ## Заголовок
                        // ========================

                        line.startsWith("## ") -> {

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            ) {

                                Text(
                                    text = formatHelpText(
                                        line.removePrefix("## ")
                                    ),

                                    style =
                                        MaterialTheme.typography
                                            .titleLarge,

                                    fontWeight = FontWeight.Bold,

                                    color = HelpOrange,

                                    modifier = Modifier.padding(
                                        bottom = 8.dp
                                    )
                                )

                                HorizontalDivider(
                                    color = HelpDividerColor
                                )
                            }
                        }

                        // ========================
                        // Подзаголовок
                        // ### Подзаголовок
                        // ========================

                        line.startsWith("### ") -> {

                            Text(
                                text = formatHelpText(
                                    line.removePrefix("### ")
                                ),

                                style =
                                    MaterialTheme.typography
                                        .titleMedium,

                                fontWeight = FontWeight.SemiBold,

                                color = HelpYellow,

                                modifier = Modifier.padding(
                                    top = 10.dp,
                                    bottom = 4.dp
                                )
                            )
                        }

                        // ========================
                        // Маркированный список
                        // - Пункт
                        // ========================

                        line.startsWith("- ") -> {

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp),

                                horizontalArrangement =
                                    Arrangement.spacedBy(10.dp)
                            ) {

                                Text(
                                    text = "•",

                                    color = HelpOrange,

                                    style =
                                        MaterialTheme.typography.bodyMedium
                                )

                                Text(
                                    text = formatHelpText(
                                        line.removePrefix("- ")
                                    ),

                                    style =
                                        MaterialTheme.typography.bodyMedium,

                                    color = HelpTextColor,

                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // ========================
                        // Нумерованный список
                        // 1. Пункт
                        // ========================

                        Regex("^\\d+\\.\\s+").containsMatchIn(
                            line
                        ) -> {

                            Text(
                                text = formatHelpText(line),

                                style =
                                    MaterialTheme.typography.bodyMedium,

                                color = HelpTextColor,

                                modifier = Modifier.padding(
                                    start = 8.dp,
                                    top = 2.dp,
                                    bottom = 2.dp
                                )
                            )
                        }

                        // ========================
                        // Обычный текст
                        // ========================

                        else -> {

                            Text(
                                text = formatHelpText(line),

                                style =
                                    MaterialTheme.typography.bodyMedium,

                                color = HelpSecondaryText,

                                modifier = Modifier.padding(
                                    vertical = 2.dp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
