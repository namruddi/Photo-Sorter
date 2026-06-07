package com.example

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MediaItem(
    val uri: Uri,
    val documentId: String,
    val displayName: String,
    val mimeType: String,
    val size: Long,
    val lastModified: Long,
    val extension: String
)

sealed interface Decision {
    object Delete : Decision
    data class Keep(val stars: Int = 0) : Decision
}

sealed interface SorterUiState {
    object Idle : SorterUiState
    data class Organizing(val message: String) : SorterUiState
    data class Active(
        val folderName: String,
        val totalCount: Int,
        val currentIndex: Int,
        val items: List<MediaItem>,
        val decisions: Map<String, Decision>, // Map of documentId to Decision
        val history: List<Int>
    ) : SorterUiState
    data class Processing(val progressMessage: String) : SorterUiState
    data class Finished(
        val deletedCount: Int,
        val renamedCount: Int
    ) : SorterUiState
    data class Error(val message: String) : SorterUiState
}

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<SorterUiState>(SorterUiState.Idle)
    val uiState = _uiState.asStateFlow()

    // Supported extensions for sorting display
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "bmp", "tiff", "tif")

    fun loadDirectory(context: Context, treeUri: Uri) {
        viewModelScope.launch {
            _uiState.value = SorterUiState.Organizing("Сканирование папки, подготовка и сортировка файлов...")
            
            try {
                val state = withContext(Dispatchers.IO) {
                    processDirectory(context, treeUri)
                }
                _uiState.value = state
            } catch (e: Exception) {
                e.printStackTrace()
                _uiState.value = SorterUiState.Error("Не удалось прочитать папку: ${e.localizedMessage}")
            }
        }
    }

    private fun processDirectory(context: Context, treeUri: Uri): SorterUiState {
        val resolver = context.contentResolver
        val parentDocumentId = DocumentsContract.getTreeDocumentId(treeUri) ?: return SorterUiState.Error("Неверный формат директории SAF.")
        val parentDocumentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocumentId)

        // Get parent folder name
        var folderName = "Photos"
        resolver.query(
            parentDocumentUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                folderName = cursor.getString(0) ?: "Photos"
            }
        }

        // Retrieve children
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val allItems = mutableListOf<MediaItem>()
        
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val dateIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIndex)
                val name = cursor.getString(nameIndex) ?: continue
                val mime = cursor.getString(mimeIndex) ?: ""
                val size = if (sizeIndex >= 0) cursor.getLong(sizeIndex) else 0L
                val lastMod = if (dateIndex >= 0) cursor.getLong(dateIndex) else 0L
                
                val itemUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val ext = name.substringAfterLast('.', "").lowercase()
                
                allItems.add(
                    MediaItem(
                        uri = itemUri,
                        documentId = docId,
                        displayName = name,
                        mimeType = mime,
                        size = size,
                        lastModified = lastMod,
                        extension = ext
                    )
                )
            }
        }

        if (allItems.isEmpty()) {
            return SorterUiState.Active(
                folderName = folderName,
                totalCount = 0,
                currentIndex = 0,
                items = emptyList(),
                decisions = emptyMap(),
                history = emptyList()
            )
        }

        // Categorize GIF/Video vs Sorting Photos
        val videoItems = mutableListOf<MediaItem>()
        val gifItems = mutableListOf<MediaItem>()
        val photoSortableItems = mutableListOf<MediaItem>()

        for (item in allItems) {
            val mime = item.mimeType.lowercase()
            val ext = item.extension.lowercase()
            
            val isVideo = mime.startsWith("video/") || ext in setOf("mp4", "mkv", "avi", "mov", "3gp", "webm")
            val isGif = mime == "image/gif" || ext == "gif"
            
            if (isVideo) {
                videoItems.add(item)
            } else if (isGif) {
                gifItems.add(item)
            } else if (mime.startsWith("image/") || ext in imageExtensions) {
                photoSortableItems.add(item)
            }
        }

        // 1. Move GIFs and Videos to subfolders structure (immediately upon choosing folder)
        var videoFolderId: String? = null
        var gifFolderId: String? = null

        // Detect if Gif and Video subdirectories already exist
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx)
                val name = cursor.getString(nameIdx)
                val mime = cursor.getString(mimeIdx)
                
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (name.equals("Video", ignoreCase = true)) {
                        videoFolderId = docId
                    } else if (name.equals("Gif", ignoreCase = true)) {
                        gifFolderId = docId
                    }
                }
            }
        }

        // Create Video subdirectory if it has files and doesn't exist yet
        if (videoFolderId == null && videoItems.isNotEmpty()) {
            try {
                val createdUri = DocumentsContract.createDocument(
                    resolver,
                    parentDocumentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    "Video"
                )
                if (createdUri != null) {
                    videoFolderId = DocumentsContract.getDocumentId(createdUri)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Create Gif subdirectory if it has files and doesn't exist yet
        if (gifFolderId == null && gifItems.isNotEmpty()) {
            try {
                val createdUri = DocumentsContract.createDocument(
                    resolver,
                    parentDocumentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    "Gif"
                )
                if (createdUri != null) {
                    gifFolderId = DocumentsContract.getDocumentId(createdUri)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Execute moving video files
        if (videoFolderId != null && videoItems.isNotEmpty()) {
            val targetFolderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, videoFolderId!!)
            for (item in videoItems) {
                moveDocumentSafely(resolver, item.uri, parentDocumentUri, targetFolderUri, item.displayName, item.mimeType)
            }
        }

        // Execute moving gif files
        if (gifFolderId != null && gifItems.isNotEmpty()) {
            val targetFolderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, gifFolderId!!)
            for (item in gifItems) {
                moveDocumentSafely(resolver, item.uri, parentDocumentUri, targetFolderUri, item.displayName, item.mimeType)
            }
        }

        // 2. Sort photos by type: first jpg, jpeg, png, then other formats (webp, bmp, tiff etc.)
        val sortedPhotos = photoSortableItems.sortedWith { a, b ->
            val extA = a.extension.lowercase()
            val extB = b.extension.lowercase()
            
            val isPrimaryA = (extA == "jpg" || extA == "jpeg" || extA == "png")
            val isPrimaryB = (extB == "jpg" || extB == "jpeg" || extB == "png")
            
            if (isPrimaryA && !isPrimaryB) {
                -1
            } else if (!isPrimaryA && isPrimaryB) {
                1
            } else {
                // Same category - sort by last modified (newest first) or by name
                val dateCmp = b.lastModified.compareTo(a.lastModified)
                if (dateCmp != 0) {
                    dateCmp
                } else {
                    a.displayName.compareTo(b.displayName, ignoreCase = true)
                }
            }
        }

        return SorterUiState.Active(
            folderName = folderName,
            totalCount = sortedPhotos.size,
            currentIndex = 0,
            items = sortedPhotos,
            decisions = emptyMap(),
            history = emptyList()
        )
    }

    private fun moveDocumentSafely(
        resolver: ContentResolver,
        sourceUri: Uri,
        parentUri: Uri,
        targetParentUri: Uri,
        fileName: String,
        mimeType: String
    ): Boolean {
        return try {
            val resultUri = DocumentsContract.moveDocument(
                resolver,
                sourceUri,
                parentUri,
                targetParentUri
            )
            resultUri != null
        } catch (e: Exception) {
            // Fallback Copy-Then-Delete pattern
            try {
                val newDocUri = DocumentsContract.createDocument(
                    resolver,
                    targetParentUri,
                    mimeType,
                    fileName
                ) ?: return false

                resolver.openInputStream(sourceUri)?.use { input ->
                    resolver.openOutputStream(newDocUri)?.use { output ->
                        input.copyTo(output)
                    }
                }
                DocumentsContract.deleteDocument(resolver, sourceUri)
                true
            } catch (ex: Exception) {
                ex.printStackTrace()
                false
            }
        }
    }

    fun markDelete() {
        val state = _uiState.value as? SorterUiState.Active ?: return
        if (state.items.isEmpty() || state.currentIndex >= state.items.size) return

        val currentItem = state.items[state.currentIndex]
        val updatedDecisions = state.decisions.toMutableMap()
        updatedDecisions[currentItem.documentId] = Decision.Delete

        val updatedHistory = state.history.toMutableList()
        updatedHistory.add(state.currentIndex)

        val nextIndex = state.currentIndex + 1

        _uiState.value = state.copy(
            currentIndex = nextIndex,
            decisions = updatedDecisions,
            history = updatedHistory
        )
    }

    fun markKeep() {
        val state = _uiState.value as? SorterUiState.Active ?: return
        if (state.items.isEmpty() || state.currentIndex >= state.items.size) return

        val currentItem = state.items[state.currentIndex]
        val updatedDecisions = state.decisions.toMutableMap()
        updatedDecisions[currentItem.documentId] = Decision.Keep(stars = 0)

        val updatedHistory = state.history.toMutableList()
        updatedHistory.add(state.currentIndex)

        val nextIndex = state.currentIndex + 1

        _uiState.value = state.copy(
            currentIndex = nextIndex,
            decisions = updatedDecisions,
            history = updatedHistory
        )
    }

    fun markKeepWithStars(stars: Int) {
        val state = _uiState.value as? SorterUiState.Active ?: return
        if (state.items.isEmpty() || state.currentIndex >= state.items.size) return

        val currentItem = state.items[state.currentIndex]
        val updatedDecisions = state.decisions.toMutableMap()
        updatedDecisions[currentItem.documentId] = Decision.Keep(stars = stars.coerceIn(1, 4))

        val updatedHistory = state.history.toMutableList()
        updatedHistory.add(state.currentIndex)

        val nextIndex = state.currentIndex + 1

        _uiState.value = state.copy(
            currentIndex = nextIndex,
            decisions = updatedDecisions,
            history = updatedHistory
        )
    }

    fun goBack() {
        val state = _uiState.value as? SorterUiState.Active ?: return
        if (state.history.isEmpty()) return

        val prevHistory = state.history.toMutableList()
        val prevIndex = prevHistory.removeAt(prevHistory.size - 1)

        // Keep current decisions for other files but optionally revert any pending change on this reverted file
        val updatedDecisions = state.decisions.toMutableMap()
        val revertedItem = state.items[prevIndex]
        updatedDecisions.remove(revertedItem.documentId) // remove old decision to let user re-classify or start fresh

        _uiState.value = state.copy(
            currentIndex = prevIndex,
            decisions = updatedDecisions,
            history = prevHistory
        )
    }

    fun setIndex(index: Int) {
        val state = _uiState.value as? SorterUiState.Active ?: return
        if (index in 0 until state.items.size) {
            val updatedHistory = state.history.toMutableList()
            updatedHistory.add(state.currentIndex)

            _uiState.value = state.copy(
                currentIndex = index,
                history = updatedHistory
            )
        }
    }

    fun applyChanges(context: Context) {
        val state = _uiState.value as? SorterUiState.Active ?: return
        
        viewModelScope.launch {
            _uiState.value = SorterUiState.Processing("Применение изменений. Удаление и переименование файлов...")
            
            try {
                val result = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    var deletedCount = 0
                    var renamedCount = 0
                    var sequenceIndex = 1

                    for (item in state.items) {
                        val decision = state.decisions[item.documentId]
                        if (decision == null) {
                            // If user bypassed or didn't mark explicitly, it's considered untouched
                            continue
                        }

                        when (decision) {
                            is Decision.Delete -> {
                                try {
                                    DocumentsContract.deleteDocument(resolver, item.uri)
                                    deletedCount++
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                            is Decision.Keep -> {
                                try {
                                    val starsStr = "★".repeat(decision.stars)
                                    val starSuffix = if (starsStr.isNotEmpty()) "_$starsStr" else ""
                                    
                                    val extensionWithDot = if (item.extension.isNotEmpty()) ".${item.extension}" else ""
                                    val newName = "${state.folderName}_${sequenceIndex}${starSuffix}${extensionWithDot}"
                                    
                                    val renamedUri = DocumentsContract.renameDocument(resolver, item.uri, newName)
                                    if (renamedUri != null) {
                                        renamedCount++
                                        sequenceIndex++
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    // Try fallback rename without the extension if renaming failed (some SAF providers differ)
                                    try {
                                        val starsStr = "★".repeat(decision.stars)
                                        val starSuffix = if (starsStr.isNotEmpty()) "_$starsStr" else ""
                                        val newNameNoExt = "${state.folderName}_${sequenceIndex}${starSuffix}"
                                        val renamedUri = DocumentsContract.renameDocument(resolver, item.uri, newNameNoExt)
                                        if (renamedUri != null) {
                                            renamedCount++
                                            sequenceIndex++
                                        }
                                    } catch (ex: Exception) {
                                        ex.printStackTrace()
                                    }
                                }
                            }
                        }
                    }
                    Pair(deletedCount, renamedCount)
                }

                _uiState.value = SorterUiState.Finished(
                    deletedCount = result.first,
                    renamedCount = result.second
                )
            } catch (e: Exception) {
                e.printStackTrace()
                _uiState.value = SorterUiState.Error("Ошибка сохранения изменений: ${e.localizedMessage}")
            }
        }
    }

    fun loadAnother() {
        _uiState.value = SorterUiState.Idle
    }
}
