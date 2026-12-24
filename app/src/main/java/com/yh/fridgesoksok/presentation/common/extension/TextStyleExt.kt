package com.yh.fridgesoksok.presentation.common.extension

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak

// Korean wraps between words instead of mid-word. Android 13+ honours wordBreak; older versions keep their wrapping.
private val KoreanLineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)

// Phrase wrapping only applies to text in a Korean locale; without this, phones set to another language split words.
private val KoreanLocale = LocaleList("ko-KR")

/** Wraps Korean text between words (not mid-word) on every phone, whatever its language. */
fun TextStyle.koreanWordWrap(): TextStyle = copy(
    lineBreak = KoreanLineBreak,
    localeList = KoreanLocale
)

/**
 * The same word wrapping for a short centred message, with lines of even length:
 * no word left alone on the last line, and a two-sentence message breaks between its sentences.
 */
fun TextStyle.koreanBalancedWrap(): TextStyle = koreanWordWrap().copy(
    lineBreak = KoreanLineBreak.copy(strategy = LineBreak.Strategy.Balanced)
)
