package com.github.dixtdf.intellijpluginbackup.action

import com.github.dixtdf.intellijpluginbackup.MyBundle
import com.google.gson.GsonBuilder
import com.intellij.ide.plugins.IdeaPluginDescriptor
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.VirtualFileWrapper
import java.io.File

class BackupAction : AnAction() {

    init {
        templatePresentation.text = MyBundle.message("action.BackupAction.text")
        templatePresentation.description = MyBundle.message("action.BackupAction.description")
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project
        val loadedPlugins: List<IdeaPluginDescriptor> = PluginManagerCore.loadedPlugins
        val customPluginsData = loadedPlugins
            .filter { !it.isBundled }
            .map { plugin ->
                mapOf(
                    "name" to plugin.name,
                    "pluginId" to plugin.pluginId.idString,
                    "version" to plugin.version
                )
            }
        if (customPluginsData.isEmpty()) {
            Messages.showInfoMessage(project, MyBundle["action.backup.user-plugin-empty"], MyBundle["hint"])
            return
        }
        val saverDescriptor = FileSaverDescriptor(
            MyBundle["action.backup.export-plugin-backup.title"],
            MyBundle["action.backup.export-plugin-backup.description"],
            "json"
        )
        val dialog = FileChooserFactory.getInstance().createSaveFileDialog(saverDescriptor, project)
        val fileWrapper: VirtualFileWrapper? = dialog.save("installed-plugins-backup.json")
        fileWrapper?.let { wrapper ->
            try {
                val gson = GsonBuilder().setPrettyPrinting().create()
                val jsonString = gson.toJson(customPluginsData)
                val file: File = wrapper.file
                file.writeText(jsonString, Charsets.UTF_8)
                Messages.showInfoMessage(
                    project,
                    MyBundle.message("action.backup.export-plugin-backup.export.path", file.absolutePath),
                    MyBundle["success"]
                )
            } catch (ex: Exception) {
                Messages.showErrorDialog(
                    project,
                    MyBundle.message("action.backup.export-plugin-backup.export.error", ex.message ?: ""),
                    MyBundle["error"]
                )
            }
        }
    }

    override fun update(e: AnActionEvent) {}

}
