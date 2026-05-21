package com.github.dixtdf.intellijpluginbackup.action

import com.github.dixtdf.intellijpluginbackup.MyBundle
import com.intellij.openapi.actionSystem.DefaultActionGroup

class BackupGroup : DefaultActionGroup() {
    init {
        templatePresentation.text = MyBundle.message("action.BackupGroup.text")
        templatePresentation.description = MyBundle.message("action.BackupGroup.description")
    }
}
