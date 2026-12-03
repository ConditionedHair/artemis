package com.github.conditioner.artemis.ui.control

/** An interactive widget with a statically typed value. */
interface InputControl<T> : InteractiveElement {
    var value: T
}
