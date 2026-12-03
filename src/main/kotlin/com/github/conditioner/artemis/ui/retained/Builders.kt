package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.input.InputCodes
import java.awt.Color

fun Container.text(text: String = "", configure: Text.() -> Unit = {}): Text =
    add(Text(text).apply(configure))

/** A trailing lambda is always the action, never a build-time configuration block. */
fun Container.button(
    text: String = "",
    configure: Button.() -> Unit = {},
    onClick: () -> Unit,
): Button = add(Button(text, onClick).apply(configure))

fun Container.toggle(
    checked: Boolean = false,
    configure: Toggle.() -> Unit = {},
    onCheckedChange: (Boolean) -> Unit = {},
): Toggle = add(Toggle(checked, onCheckedChange).apply(configure))

fun Container.slider(
    value: Double = 0.0,
    range: ClosedFloatingPointRange<Double> = 0.0..1.0,
    configure: Slider.() -> Unit = {},
    onValueChange: (Double) -> Unit = {},
): Slider = add(Slider(value, range, onValueChange).apply(configure))

fun <T> Container.choice(
    options: List<T>,
    value: T,
    label: (T) -> String = { it.toString() },
    configure: Choice<T>.() -> Unit = {},
    onValueChange: (T) -> Unit = {},
): Choice<T> = add(Choice(options, value, label, onValueChange).apply(configure))

fun Container.textField(
    value: String = "",
    placeholder: String = "",
    configure: TextField.() -> Unit = {},
    onValueChange: (String) -> Unit = {},
): TextField = add(TextField(value, placeholder, onValueChange).apply(configure))

fun Container.keyField(
    value: InputCodes.InputMapping? = null,
    configure: KeyField.() -> Unit = {},
    onValueChange: (InputCodes.InputMapping?) -> Unit = {},
): KeyField = add(KeyField(value, onValueChange).apply(configure))

fun Container.colorField(
    value: Color = Color.WHITE,
    configure: ColorField.() -> Unit = {},
    onValueChange: (Color) -> Unit = {},
): ColorField = add(ColorField(value, onValueChange).apply(configure))

fun Container.box(configure: Box.() -> Unit = {}): Box = add(Box().apply(configure))

fun Container.column(configure: Column.() -> Unit = {}): Column = add(Column().apply(configure))

fun Container.row(configure: Row.() -> Unit = {}): Row = add(Row().apply(configure))

fun Container.grid(columns: Int = 2, configure: Grid.() -> Unit = {}): Grid =
    add(Grid(columns).apply(configure))

fun Container.scroll(configure: Scroll.() -> Unit = {}): Scroll = add(Scroll().apply(configure))
