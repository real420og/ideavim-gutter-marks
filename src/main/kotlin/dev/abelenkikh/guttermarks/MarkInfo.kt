package dev.abelenkikh.guttermarks

import com.intellij.openapi.vfs.VirtualFile

data class MarkInfo(
    val key: Char,
    val line: Int,
    val file: VirtualFile?,
)
