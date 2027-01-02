package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.ichiyotsu.codesign.blur.CodesignDropdownItem
import io.github.ichiyotsu.codesign.blur.CodesignDropdownMenu

/** Shared Codesign popup; caller owns actual selection and dismissal. */
@Composable
fun TokiDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    focusable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) = CodesignDropdownMenu(expanded, onDismissRequest, modifier, focusable = focusable, content = content)

@Composable
fun TokiSelectableMenuItem(selected: Boolean, label: String, onClick: () -> Unit) =
    CodesignDropdownItem(label, selected, onClick)
