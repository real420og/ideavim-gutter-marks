package dev.abelenkikh.guttermarks

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.RangeHighlighter
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.util.Alarm
import java.util.concurrent.ConcurrentHashMap

class GutterMarksController(private val project: Project) : Disposable {
    private val alarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, this)
    private val reader = IdeaVimMarksReader()
    private val rendered = ConcurrentHashMap<Editor, RenderedMarks>()

    fun start() {
        Disposer.register(project, this)
        EditorFactory.getInstance().addEditorFactoryListener(object : EditorFactoryListener {
            override fun editorReleased(event: EditorFactoryEvent) = clear(event.editor)
        }, this)
        scheduleRefresh()
    }

    private fun scheduleRefresh() {
        alarm.addRequest({
            if (!project.isDisposed) {
                refreshAllEditors()
                scheduleRefresh()
            }
        }, REFRESH_DELAY_MS)
    }

    private fun refreshAllEditors() {
        EditorFactory.getInstance().allEditors
            .filter { it.project == project && !it.isDisposed && it.contentComponent.isShowing }
            .forEach(::refresh)
    }

    private fun refresh(editor: Editor) {
        val settings = ApplicationManager.getApplication().getService(GutterMarksSettings::class.java)
        val currentFile = FileDocumentManager.getInstance().getFile(editor.document)
        val visible = reader.read(editor)
            .asSequence()
            .filter { settings.isVisible(it.key) }
            .filter { it.file == null || it.file == currentFile }
            .groupBy { it.line }
            .mapNotNull { (line, marksAtLine) ->
                if (line !in 0 until editor.document.lineCount) return@mapNotNull null

                val mark = marksAtLine
                    .asSequence()
                    .map { it.key }
                    .distinct()
                    .minWithOrNull(compareBy<Char> { markSortOrder(it) }.thenBy { it })
                    ?: return@mapNotNull null

                line to mark
            }
            .toMap()

        val previous = rendered[editor]
        if (previous?.marks == visible) return

        clear(editor)
        if (visible.isEmpty()) return

        val highlighters = mutableListOf<RangeHighlighter>()
        val document = editor.document

        visible.forEach { (line, mark) ->
            val offset = document.getLineStartOffset(line)
            val highlighter = editor.markupModel.addRangeHighlighter(
                offset,
                offset,
                HighlighterLayer.ADDITIONAL_SYNTAX,
                null,
                HighlighterTargetArea.LINES_IN_RANGE,
            )
            highlighter.gutterIconRenderer = MarkGutterRenderer(mark.toString())
            highlighters += highlighter
        }
        rendered[editor] = RenderedMarks(visible, highlighters)
    }

    private fun markSortOrder(mark: Char): Int = when (mark) {
        // Automatic and special marks have priority over user-defined local marks.
        in 'a'..'z' -> 1
        in 'A'..'Z' -> 2
        else -> 0
    }

    private fun clear(editor: Editor) {
        rendered.remove(editor)?.highlighters?.forEach { highlighter ->
            if (highlighter.isValid) editor.markupModel.removeHighlighter(highlighter)
        }
    }

    override fun dispose() {
        alarm.cancelAllRequests()
        rendered.keys.toList().forEach(::clear)
        rendered.clear()
    }

    private data class RenderedMarks(
        val marks: Map<Int, Char>,
        val highlighters: List<RangeHighlighter>,
    )

    private companion object {
        const val REFRESH_DELAY_MS = 1_000
    }
}
