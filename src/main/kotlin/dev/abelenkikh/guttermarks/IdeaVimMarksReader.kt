package dev.abelenkikh.guttermarks

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * Reflection is intentionally isolated here because IdeaVim's plugin API is still evolving.
 * The rest of the plugin only depends on the stable IntelliJ Platform editor API.
 */
class IdeaVimMarksReader {
    private val log = Logger.getInstance(IdeaVimMarksReader::class.java)
    private val injectorProvider by lazy { findInjectorProvider() }
    private val vimEditorMethods = ConcurrentHashMap<VimEditorMethodKey, Method>()
    private val markCollectionMethods = ConcurrentHashMap<Class<*>, List<Method>>()
    private val zeroArgMethods = ConcurrentHashMap<ZeroArgKey, Method>()

    fun read(editor: Editor): List<MarkInfo> = runCatching {
        val injector = findInjector() ?: return emptyList()
        val markService = callZeroArg(injector, "getMarkService", "markService") ?: return emptyList()
        val vimEditor = toVimEditor(editor)

        invokeMarkCollections(markService, editor, vimEditor)
            .flatMap(::flattenRawMarks)
            .mapNotNull { raw -> toMarkInfo(raw.value, raw.keyHint, editor) }
            // Global marks (A-Z) are intentionally excluded. This plugin only
            // renders marks local to the current file: a-z and special marks.
            .filterNot { it.key in 'A'..'Z' }
            .distinctBy { Triple(it.key, it.line, it.file?.path) }
    }.onFailure {
        log.debug("Unable to read IdeaVim marks", it)
    }.getOrDefault(emptyList())

    private fun findInjector(): Any? =
        injectorProvider?.let { provider -> runCatching { provider.invoke() }.getOrNull() }

    private fun findInjectorProvider(): (() -> Any?)? {
        val candidates = listOf(
            "com.maddyhome.idea.vim.api.VimInjectorKt" to listOf("getInjector"),
            "com.maddyhome.idea.vim.api.InjectorKt" to listOf("getInjector"),
        )
        for ((className, methods) in candidates) {
            val clazz = runCatching { Class.forName(className) }.getOrNull() ?: continue
            for (method in methods) {
                runCatching { clazz.getMethod(method) }
                    .getOrNull()
                    ?.let { injectorMethod -> return { injectorMethod.invoke(null) } }
            }
        }
        return null
    }

    private fun toVimEditor(editor: Editor): Any? {
        val candidates = listOf(
            "com.maddyhome.idea.vim.newapi.IjVimEditorKt" to listOf("vim", "getVim"),
            "com.maddyhome.idea.vim.newapi.IjVimEditor" to listOf("getVimEditor"),
        )
        for ((className, names) in candidates) {
            val key = VimEditorMethodKey(editor.javaClass, className, names.toSet())
            val method = vimEditorMethods.computeIfAbsent(key, ::findVimEditorMethod)

            if (method !== NO_METHOD) {
                return runCatching { method.invoke(null, editor) }.getOrNull()
            }
        }
        return null
    }

    /**
     * Different IdeaVim versions expose marks through slightly different methods.
     * We intentionally collect all compatible mark collections instead of stopping at
     * the first one, because local and automatic marks can be exposed separately.
     */
    private fun invokeMarkCollections(service: Any, editor: Editor, vimEditor: Any?): List<Any> {
        val args = listOfNotNull(vimEditor, editor)
        val result = mutableListOf<Any>()

        markCollectionMethods.computeIfAbsent(service.javaClass) { serviceClass ->
            serviceClass.methods
                .filter { it.name in MARK_COLLECTION_METHOD_NAMES && it.parameterCount in 0..1 }
        }
            .forEach { method ->
                when (method.parameterCount) {
                    0 -> runCatching { method.invoke(service) }.getOrNull()?.let(result::add)
                    1 -> args.forEach { arg ->
                        if (method.parameterTypes[0].isAssignableFrom(arg.javaClass)) {
                            runCatching { method.invoke(service, arg) }.getOrNull()?.let(result::add)
                        }
                    }
                }
            }

        return result
    }

    private fun findVimEditorMethod(key: VimEditorMethodKey): Method =
        runCatching { Class.forName(key.adapterClassName) }
            .getOrNull()
            ?.methods
            ?.firstOrNull {
                it.name in key.names &&
                    it.parameterCount == 1 &&
                    it.parameterTypes[0].isAssignableFrom(key.editorClass)
            }
            ?: NO_METHOD

    private fun flattenRawMarks(value: Any): List<RawMark> = when (value) {
        // IdeaVim getAllMarksForFile returns Kotlin Pair<ImmutableVimCaret?, Mark>.
        // The mark is the second component; the caret is only ownership metadata.
        is Pair<*, *> -> value.second?.let(::flattenRawMarks).orEmpty()
        is Map.Entry<*, *> -> value.value?.let(::flattenRawMarks).orEmpty()
        is Map<*, *> -> value.entries.flatMap { (key, entryValue) ->
            if (entryValue == null) {
                emptyList()
            } else {
                flattenRawMarks(entryValue).map { raw ->
                    raw.copy(keyHint = raw.keyHint ?: key.toMarkChar())
                }
            }
        }
        is Iterable<*> -> value.filterNotNull().flatMap(::flattenRawMarks)
        is Array<*> -> value.filterNotNull().flatMap(::flattenRawMarks)
        else -> listOf(RawMark(value = value))
    }

    private fun toMarkInfo(raw: Any, keyHint: Char?, editor: Editor): MarkInfo? {
        val key = extractChar(raw, "getKey", "getMark", "getName", "key", "mark", "name")
            ?: keyHint
            ?: return null
        val line = extractInt(raw, "getLine", "getLogicalLine", "line", "logicalLine") ?: return null
        val path = extractString(raw, "getFilename", "getFilePath", "getPath", "filename", "filePath", "path")
        val file = path?.let { LocalFileSystem.getInstance().findFileByPath(it) }
            ?: editor.virtualFile()
        return MarkInfo(key, line, file)
    }

    private fun Editor.virtualFile(): VirtualFile? =
        FileDocumentManager.getInstance().getFile(document)

    private fun callZeroArg(target: Any, vararg names: String): Any? =
        zeroArgMethods.computeIfAbsent(ZeroArgKey(target.javaClass, names.toSet())) { key ->
            key.targetClass.methods.firstOrNull { it.name in key.names && it.parameterCount == 0 }
                ?: return@computeIfAbsent NO_METHOD
        }
            .takeUnless { it === NO_METHOD }
            ?.let { runCatching { it.invoke(target) }.getOrNull() }

    private fun extractChar(target: Any, vararg names: String): Char? =
        extract(target, *names)?.toMarkChar()

    private fun Any?.toMarkChar(): Char? = when (this) {
        is Char -> this
        is String -> singleOrNull()
        null -> null
        else -> toString().singleOrNull()
    }

    private fun extractInt(target: Any, vararg names: String): Int? =
        extract(target, *names)?.let { value ->
            when (value) {
                is Number -> value.toInt()
                else -> value.toString().toIntOrNull()
            }
        }

    private fun extractString(target: Any, vararg names: String): String? =
        extract(target, *names)?.toString()

    private fun extract(target: Any, vararg names: String): Any? {
        target.javaClass.methods
            .firstOrNull { it.name in names && it.parameterCount == 0 }
            ?.let { return runCatching { it.invoke(target) }.getOrNull() }

        for (name in names) {
            runCatching {
                target.javaClass.declaredFields
                    .firstOrNull { it.name == name }
                    ?.also { it.isAccessible = true }
                    ?.get(target)
            }.getOrNull()?.let { return it }
        }
        return null
    }

    private data class RawMark(
        val value: Any,
        val keyHint: Char? = null,
    )

    private data class ZeroArgKey(
        val targetClass: Class<*>,
        val names: Set<String>,
    )

    private data class VimEditorMethodKey(
        val editorClass: Class<*>,
        val adapterClassName: String,
        val names: Set<String>,
    )

    private companion object {
        val MARK_COLLECTION_METHOD_NAMES = setOf(
            // Current IdeaVim API. Returns List<Pair<ImmutableVimCaret?, Mark>>
            // and can include local, global and automatic marks associated with the current file.
            // Global A-Z marks are filtered out after conversion.
            "getAllMarksForFile",

            // Compatibility fallbacks for older/newer IdeaVim versions.
            "getAllMarks",
            "getMarks",
            "getLocalMarks",
            "getAllLocalMarks",
            "getGlobalMarks",
            "getAllGlobalMarks",
            "getFileMarks",
            "getAllFileMarks",
        )

        val NO_METHOD: Method = String::class.java.getMethod("toString")
    }
}
