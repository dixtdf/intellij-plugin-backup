package com.github.dixtdf.intellijpluginbackup.action

import com.github.dixtdf.intellijpluginbackup.MyBundle
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.intellij.ide.plugins.RepositoryHelper
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.updateSettings.impl.PluginDownloader
import java.io.File

class RestoreAction : AnAction() {

    init {
        templatePresentation.text = MyBundle.message("action.RestoreAction.text")
        templatePresentation.description = MyBundle.message("action.RestoreAction.description")
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project

        val chooserDescriptor = FileChooserDescriptor(true, false, false, false, false, false)
            .withTitle(MyBundle.message("action.restore.chooser.title"))
            .withDescription(MyBundle.message("action.restore.chooser.description"))
            .withExtensionFilter("json")

        val fileChooser = FileChooserFactory.getInstance().createFileChooser(chooserDescriptor, project, null)
        val virtualFiles = fileChooser.choose(project)

        if (virtualFiles.isEmpty()) return
        val selectedFile = File(virtualFiles[0].path)

        try {
            val jsonString = selectedFile.readText(Charsets.UTF_8)
            val gson = Gson()
            val listType = object : TypeToken<List<Map<String, Any>>>() {}.type
            val backupPlugins: List<Map<String, Any>> = gson.fromJson(jsonString, listType)
            val pluginIds = backupPlugins.mapNotNull { it["pluginId"] as? String }
            if (pluginIds.isEmpty()) {
                Messages.showInfoMessage(
                    project,
                    MyBundle.message("action.restore.error.no-valid-id"),
                    MyBundle.message("hint")
                )
                return
            }
            batchInstall(project, pluginIds)
        } catch (ex: Exception) {
            Messages.showErrorDialog(
                project,
                MyBundle.message("action.restore.error.read-failed", ex.message ?: ""),
                MyBundle.message("error")
            )
            ex.printStackTrace()
        }
    }

    /**
     * 批量恢复安装插件（共享一个后台任务和进度条）
     */
    private fun batchInstall(project: Project?, pluginIdStrings: List<String>) {
        object : Task.Backgroundable(project, MyBundle.message("action.restore.task.title"), true) {
            override fun run(indicator: ProgressIndicator) {
                val total = pluginIdStrings.size
                var successCount = 0

                pluginIdStrings.forEachIndexed { index, idString ->
                    // 检查用户是否点击了进度条上的取消按钮
                    if (indicator.isCanceled) return@run

                    try {
                        // 更新进度条状态
                        indicator.text = MyBundle.message("action.restore.progress.text", index + 1, total, idString)
                        indicator.fraction = (index.toDouble() / total)

                        val pluginId = PluginId.findId(idString) ?: return@forEachIndexed
                        val mutableSetOf = mutableSetOf<PluginId?>().apply { add(pluginId) }

                        // 联网获取
                        val loadPlugins = RepositoryHelper.loadPlugins(mutableSetOf)
                        val pluginNode = loadPlugins.firstOrNull() ?: return@forEachIndexed

                        // 创建下载器
                        val downloader = PluginDownloader.createDownloader(pluginNode)
                        indicator.text2 = MyBundle.message("action.restore.progress.downloading", pluginNode.name)

                        if (downloader.prepareToInstall(indicator)) {
                            // 切回 UI 线程真正执行解压和安装
                            ApplicationManager.getApplication().invokeAndWait {
                                try {
                                    downloader.install()
                                    successCount++
                                    println(MyBundle.message("action.restore.log.success", pluginNode.name))
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                        }
                    } catch (e: Exception) {
                        println(MyBundle.message("action.restore.log.failed", idString, e.message ?: ""))
                        e.printStackTrace()
                    }
                }
                ApplicationManager.getApplication().invokeLater {
                    Messages.showInfoMessage(
                        project,
                        MyBundle.message("action.restore.result.message", successCount, total),
                        MyBundle.message("action.restore.result.title")
                    )
                }
            }
        }.queue()
    }

    override fun update(e: AnActionEvent) {}
}
