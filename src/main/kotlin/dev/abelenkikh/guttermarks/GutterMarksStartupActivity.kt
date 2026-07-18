package dev.abelenkikh.guttermarks

import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity

class GutterMarksStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        GutterMarksController(project).start()
    }
}
