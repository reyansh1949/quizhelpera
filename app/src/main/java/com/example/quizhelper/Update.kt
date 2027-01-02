package com.example.quizhelper

import android.content.Context

object Update {
    fun blocked(c: Context): Boolean = false

    fun check(c: Context, minGapMs: Long) {
        // Forced update disabled.
    }
}
