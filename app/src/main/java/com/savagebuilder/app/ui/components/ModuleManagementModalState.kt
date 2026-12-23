package com.savagebuilder.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.savagebuilder.app.model.CustomAbilityDraft
import com.savagebuilder.app.model.CustomEdgeDraft
import com.savagebuilder.app.model.CustomHindranceDraft
import com.savagebuilder.app.model.CustomModuleFilterType
import com.savagebuilder.app.model.CustomModuleMetadata
import com.savagebuilder.app.model.CustomModuleParsePreview
import com.savagebuilder.app.model.CustomSkillDraft

@Stable
internal class ModuleManagementModalState {
    var selectedFilter by mutableStateOf(CustomModuleFilterType.ALL)
    var filterMenuExpanded by mutableStateOf(false)
    var showGuideDialog by mutableStateOf(false)
    var pendingRawImport by mutableStateOf<Pair<String, String?>?>(null)
    var pendingPreview by mutableStateOf<CustomModuleParsePreview?>(null)
    var pendingExportModule by mutableStateOf<CustomModuleMetadata?>(null)
    var moduleToEdit by mutableStateOf<CustomModuleMetadata?>(null)
    var editingAbilityDraft by mutableStateOf<CustomAbilityDraft?>(null)
    var editingEdgeDraft by mutableStateOf<CustomEdgeDraft?>(null)
    var editingHindranceDraft by mutableStateOf<CustomHindranceDraft?>(null)
    var editingSkillDraft by mutableStateOf<CustomSkillDraft?>(null)
    var moduleToDelete by mutableStateOf<CustomModuleMetadata?>(null)
    var inlineError by mutableStateOf<String?>(null)

    fun clearPendingImport() {
        pendingRawImport = null
        pendingPreview = null
    }
}

@Composable
internal fun rememberModuleManagementModalState(): ModuleManagementModalState = remember {
    ModuleManagementModalState()
}
