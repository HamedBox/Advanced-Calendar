package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.AttachmentEntity
import com.example.data.local.entity.NoteEntity
import com.example.data.local.entity.NoteFolderEntity
import com.example.data.repository.ChecklistItem
import com.example.data.repository.ProductivityRepository
import com.example.domain.model.PriorityLevel
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SolarHijriDatePickerDialog
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.NoteCardColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class NoteFilterTab(val labelFa: String) {
    ALL("همه"),
    FAVORITES("علاقه‌مندی‌ها"),
    ARCHIVED("بایگانی"),
    TRASH("سطل زباله")
}

enum class NoteSortOption(val labelFa: String) {
    MODIFIED("تاریخ ویرایش"),
    CREATED("تاریخ ایجاد"),
    TITLE("عنوان"),
    PRIORITY("اولویت")
}

@Composable
fun NotesScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    editingNoteId: String?,
    onOpenNote: (String?) -> Unit,
    onCloseEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (editingNoteId != null) {
        val existing = state.notes.find { it.id == editingNoteId }
        NoteEditorScreen(
            existingNote = existing,
            folders = state.folders,
            state = state,
            viewModel = viewModel,
            onBack = onCloseEditor
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(NoteFilterTab.ALL) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(NoteSortOption.MODIFIED) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var confirmPermanentDeleteId by remember { mutableStateOf<String?>(null) }

    val baseList = when (activeTab) {
        NoteFilterTab.ALL -> state.notes.filter { !it.isArchived }
        NoteFilterTab.FAVORITES -> state.notes.filter { !it.isArchived && it.isFavorite }
        NoteFilterTab.ARCHIVED -> state.notes.filter { it.isArchived }
        NoteFilterTab.TRASH -> state.trashedNotes
    }

    val filtered = remember(baseList, searchQuery, selectedFolderId, sortOption) {
        baseList
            .filter { note ->
                (selectedFolderId == null || note.folderId == selectedFolderId) &&
                    (searchQuery.isBlank() ||
                        PersianFormatter.containsNormalized(note.title, searchQuery) ||
                        PersianFormatter.containsNormalized(note.content, searchQuery) ||
                        PersianFormatter.containsNormalized(note.tagsCsv, searchQuery))
            }
            .sortedWith(
                compareByDescending<NoteEntity> { it.isPinned }.then(
                    when (sortOption) {
                        NoteSortOption.MODIFIED -> compareByDescending { it.updatedAt }
                        NoteSortOption.CREATED -> compareByDescending { it.createdAt }
                        NoteSortOption.TITLE -> compareBy { it.title }
                        NoteSortOption.PRIORITY -> compareByDescending {
                            runCatching { PriorityLevel.valueOf(it.priority).weight }.getOrDefault(1)
                        }
                    }
                )
            )
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("جستجو در عنوان، متن و برچسب یادداشت...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("notes_search_input")
            )
            Box {
                IconButton(onClick = { showSortMenu = true }) {
                    Icon(Icons.Default.Sort, contentDescription = "مرتب‌سازی")
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    NoteSortOption.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.labelFa) },
                            onClick = { sortOption = opt; showSortMenu = false }
                        )
                    }
                }
            }
        }

        if (selectedIds.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("${PersianFormatter.toPersianDigits(selectedIds.size.toString())} مورد انتخاب شد")
                    Row {
                        IconButton(onClick = {
                            selectedIds.forEach { id ->
                                state.notes.find { it.id == id }?.let { n ->
                                    viewModel.saveNote(n.copy(isArchived = !n.isArchived))
                                }
                            }
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Default.Archive, contentDescription = "بایگانی گروهی")
                        }
                        IconButton(onClick = {
                            selectedIds.forEach { viewModel.trashNote(it) }
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف گروهی")
                        }
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "لغو انتخاب")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            NoteFilterTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab; selectedIds = emptySet() },
                    label = { Text(tab.labelFa) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = selectedFolderId == null,
                onClick = { selectedFolderId = null },
                label = { Text("همه پوشه‌ها") }
            )
            state.folders.forEach { folder ->
                FilterChip(
                    selected = selectedFolderId == folder.id,
                    onClick = { selectedFolderId = folder.id },
                    label = { Text(folder.name) }
                )
            }
            AssistChip(
                onClick = { showNewFolderDialog = true },
                label = { Text("+ پوشه جدید") }
            )
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Description,
                title = "یادداشتی در این بخش یافت نشد",
                subtitle = "یادداشت‌های متنی، چک‌لیست‌ها، تصاویر و فایل‌های خود را کاملاً آفلاین ذخیره کنید.",
                actionLabel = if (activeTab == NoteFilterTab.ALL) "ساخت یادداشت جدید" else null,
                onAction = if (activeTab == NoteFilterTab.ALL) { { onOpenNote("NEW") } } else null
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 90.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { note ->
                    val isSelected = selectedIds.contains(note.id)
                    NoteCardItem(
                        note = note,
                        isSelected = isSelected,
                        state = state,
                        onClick = {
                            if (selectedIds.isNotEmpty()) {
                                selectedIds = if (isSelected) selectedIds - note.id else selectedIds + note.id
                            } else if (activeTab != NoteFilterTab.TRASH) {
                                onOpenNote(note.id)
                            }
                        },
                        onLongClick = {
                            selectedIds = if (isSelected) selectedIds - note.id else selectedIds + note.id
                        },
                        onTogglePin = { viewModel.saveNote(note.copy(isPinned = !note.isPinned)) },
                        onToggleFavorite = { viewModel.saveNote(note.copy(isFavorite = !note.isFavorite)) },
                        onDuplicate = { viewModel.duplicateNote(note.id) },
                        onRestore = { viewModel.restoreNote(note.id) },
                        onDelete = {
                            if (activeTab == NoteFilterTab.TRASH) confirmPermanentDeleteId = note.id
                            else viewModel.trashNote(note.id)
                        }
                    )
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("پوشه یادداشت جدید") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("نام پوشه") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (folderName.isNotBlank()) viewModel.createFolder(folderName)
                    showNewFolderDialog = false
                }) { Text("ایجاد") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("لغو") }
            }
        )
    }

    confirmPermanentDeleteId?.let { id ->
        ConfirmDestructiveDialog(
            title = "حذف همیشگی یادداشت",
            message = "این یادداشت به صورت کامل حذف می‌شود و قابل بازیابی نخواهد بود.",
            onConfirm = {
                viewModel.permanentlyDeleteNote(id)
                confirmPermanentDeleteId = null
            },
            onDismiss = { confirmPermanentDeleteId = null }
        )
    }
}

@Composable
private fun NoteCardItem(
    note: NoteEntity,
    isSelected: Boolean,
    state: HamedNoteUiState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = SolarHijriCalendar.formatShortDate(note.updatedAt, state.prefs.calendarSystem, state.prefs.usePersianDigits)
    val checklist = remember(note.checklistJson) { ProductivityRepository.parseChecklist(note.checklistJson) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color(note.colorHex)
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.isPinned) {
                    Icon(Icons.Default.PushPin, contentDescription = "سنجاق", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                if (note.isLocked) {
                    Icon(Icons.Default.Lock, contentDescription = "خصوصی", tint = LocalSemanticColors.current.warning, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    note.title.ifBlank { "یادداشت بدون عنوان" },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF172429),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (note.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "علاقه‌مندی",
                        tint = if (note.isFavorite) Color(0xFFD97706) else Color(0xFF5F6F75)
                    )
                }
                IconButton(onClick = onLongClick, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = "انتخاب",
                        tint = Color(0xFF5F6F75)
                    )
                }
            }

            if (!note.isLocked && note.content.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF334348),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (checklist.isNotEmpty() && !note.isLocked) {
                val doneCount = checklist.count { it.checked }
                Spacer(Modifier.height(6.dp))
                Text(
                    "چک‌لیست: ${PersianFormatter.toPersianDigits("$doneCount از ${checklist.size}")} انجام شده",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF5F6F75))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (note.isTrashed) {
                        TextButton(onClick = onRestore) { Text("بازیابی") }
                        TextButton(onClick = onDelete) { Text("حذف دائم", color = LocalSemanticColors.current.expense) }
                    } else {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.PushPin, contentDescription = "سنجاق", modifier = Modifier.size(16.dp), tint = Color(0xFF455A64))
                        }
                        IconButton(onClick = onDuplicate, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "کاپی", modifier = Modifier.size(16.dp), tint = Color(0xFF455A64))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف", modifier = Modifier.size(16.dp), tint = LocalSemanticColors.current.expense)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    existingNote: NoteEntity?,
    folders: List<NoteFolderEntity>,
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val noteId = remember(existingNote) { existingNote?.id ?: UUID.randomUUID().toString() }

    var title by remember { mutableStateOf(existingNote?.title ?: "") }
    var content by remember { mutableStateOf(existingNote?.content ?: "") }
    var folderId by remember { mutableStateOf(existingNote?.folderId ?: folders.firstOrNull()?.id) }
    var tagsCsv by remember { mutableStateOf(existingNote?.tagsCsv ?: "") }
    var colorHex by remember { mutableLongStateOf(existingNote?.colorHex ?: NoteCardColors.first()) }
    var priority by remember { mutableStateOf(runCatching { PriorityLevel.valueOf(existingNote?.priority ?: "MEDIUM") }.getOrDefault(PriorityLevel.MEDIUM)) }
    var isPinned by remember { mutableStateOf(existingNote?.isPinned ?: false) }
    var isFavorite by remember { mutableStateOf(existingNote?.isFavorite ?: false) }
    var isLocked by remember { mutableStateOf(existingNote?.isLocked ?: false) }
    var scheduledDate by remember { mutableStateOf(existingNote?.scheduledDate) }
    var checklist by remember { mutableStateOf(ProductivityRepository.parseChecklist(existingNote?.checklistJson ?: "[]")) }
    var textAlignMode by remember { mutableStateOf(TextAlign.Start) }
    var newCheckText by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    // Undo / Redo stacks
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    val attachments by viewModel.productivityRepo.observeAttachments("NOTE", noteId).collectAsState(initial = emptyList())

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                viewModel.copyUriToPrivateAttachments(uri, "NOTE", noteId, "note_image_${System.currentTimeMillis()}.jpg", "image/jpeg")
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                viewModel.copyUriToPrivateAttachments(uri, "NOTE", noteId, "document_${System.currentTimeMillis()}", "application/octet-stream")
            }
        }
    }

    fun buildCurrentNote(): NoteEntity {
        val now = System.currentTimeMillis()
        return NoteEntity(
            id = noteId,
            folderId = folderId,
            title = title,
            content = content,
            checklistJson = ProductivityRepository.serializeChecklist(checklist),
            tagsCsv = tagsCsv,
            colorHex = colorHex,
            priority = priority.name,
            isFavorite = isFavorite,
            isPinned = isPinned,
            isArchived = existingNote?.isArchived ?: false,
            isLocked = isLocked,
            scheduledDate = scheduledDate,
            createdAt = existingNote?.createdAt ?: now,
            updatedAt = now
        )
    }

    // Automatic saving when content changes
    LaunchedEffect(title, content, checklist, folderId, tagsCsv, colorHex, priority, isPinned, isFavorite, isLocked, scheduledDate) {
        if (title.isNotBlank() || content.isNotBlank() || checklist.isNotEmpty()) {
            delay(700)
            viewModel.autoSaveNoteSilent(buildCurrentNote())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existingNote == null) "یادداشت جدید" else "ویرایش یادداشت") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (title.isNotBlank() || content.isNotBlank() || checklist.isNotEmpty()) {
                            viewModel.saveNote(buildCurrentNote())
                        }
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                redoStack.add(content)
                                content = undoStack.removeAt(undoStack.lastIndex)
                            }
                        }
                    ) { Icon(Icons.Default.Undo, contentDescription = "واگرد") }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                undoStack.add(content)
                                content = redoStack.removeAt(redoStack.lastIndex)
                            }
                        }
                    ) { Icon(Icons.Default.Redo, contentDescription = "انجام دوباره") }
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, title)
                            putExtra(Intent.EXTRA_TEXT, "$title\n\n$content")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری یادداشت"))
                    }) { Icon(Icons.Default.Share, contentDescription = "اشتراک‌گذاری") }
                    IconButton(onClick = {
                        viewModel.saveNote(buildCurrentNote())
                        onBack()
                    }, modifier = Modifier.testTag("save_note_button")) {
                        Icon(Icons.Default.Check, contentDescription = "ذخیره")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .background(Color(colorHex))
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Color & Flags row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                NoteCardColors.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (colorHex == hex) 2.5.dp else 1.dp,
                                color = if (colorHex == hex) MaterialTheme.colorScheme.primary else Color.Gray,
                                shape = CircleShape
                            )
                            .clickable { colorHex = hex }
                    )
                }
                FilterChip(selected = isPinned, onClick = { isPinned = !isPinned }, label = { Text("سنجاق") })
                FilterChip(selected = isLocked, onClick = { isLocked = !isLocked }, label = { Text("قفل خصوصی") })
                FilterChip(selected = scheduledDate != null, onClick = { showDatePicker = true }, label = {
                    Text(scheduledDate?.let { SolarHijriCalendar.formatShortDate(it, state.prefs.calendarSystem, state.prefs.usePersianDigits) } ?: "تاریخ تقویم")
                })
            }

            // Folder selector
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                folders.forEach { f ->
                    FilterChip(selected = folderId == f.id, onClick = { folderId = f.id }, label = { Text(f.name) })
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("عنوان یادداشت") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("note_title_input")
            )

            // Rich formatting toolbar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(4.dp)
                ) {
                    val insertToken = { token: String ->
                        undoStack.add(content)
                        redoStack.clear()
                        content = if (content.isEmpty()) token else "$content$token"
                    }
                    TextButton(onClick = { insertToken("**متن ضخیم**") }) { Text("B", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { insertToken("_متن کج_") }) { Text("I") }
                    TextButton(onClick = { insertToken("__زیرخط__") }) { Text("U") }
                    TextButton(onClick = { insertToken("~~خط‌خورده~~") }) { Text("S") }
                    TextButton(onClick = { insertToken("\n# عنوان بخش\n") }) { Text("H1") }
                    IconButton(onClick = { insertToken("\n• ") }) { Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "فهرست نقطه‌ای") }
                    IconButton(onClick = { insertToken("\n۱. ") }) { Icon(Icons.Default.FormatListNumbered, contentDescription = "فهرست شماره‌دار") }
                    IconButton(onClick = {
                        textAlignMode = when (textAlignMode) {
                            TextAlign.Start -> TextAlign.Center
                            TextAlign.Center -> TextAlign.End
                            else -> TextAlign.Start
                        }
                    }) { Icon(Icons.Default.FormatAlignRight, contentDescription = "تراز متن") }
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = {
                    if (it != content) {
                        undoStack.add(content)
                        if (undoStack.size > 30) undoStack.removeAt(0)
                        redoStack.clear()
                        content = it
                    }
                },
                label = { Text("متن یادداشت (ذخیره خودکار فعال)") },
                textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = textAlignMode),
                minLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("note_content_input")
            )

            // Interactive Checklist
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("چک‌لیست تعاملی", style = MaterialTheme.typography.titleSmall)
                    checklist.forEachIndexed { idx, item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = item.checked,
                                onCheckedChange = { c ->
                                    checklist = checklist.toMutableList().also { it[idx] = item.copy(checked = c) }
                                }
                            )
                            Text(item.text, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.convertChecklistToTask(noteId, item.text) }) {
                                Text("تبدیل به کار", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = {
                                checklist = checklist.toMutableList().also { it.removeAt(idx) }
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "حذف مورد", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCheckText,
                            onValueChange = { newCheckText = it },
                            placeholder = { Text("مورد چک‌لیست جدید...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = {
                            if (newCheckText.isNotBlank()) {
                                checklist = checklist + ChecklistItem(text = newCheckText.trim())
                                newCheckText = ""
                            }
                        }) { Text("افزودن") }
                    }
                }
            }

            // Attachments (Zero-permission Photo Picker & Document Picker)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("پیوست تصویر")
                }
                OutlinedButton(
                    onClick = { docPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("پیوست سند")
                }
            }

            if (attachments.isNotEmpty()) {
                attachments.forEach { att: AttachmentEntity ->
                    Card {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            if (att.mimeType.startsWith("image")) {
                                AsyncImage(
                                    model = File(att.localPath),
                                    contentDescription = att.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Icon(Icons.Default.InsertDriveFile, contentDescription = null, modifier = Modifier.size(36.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(att.fileName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = {
                                scope.launch { viewModel.productivityRepo.deleteAttachment(att) }
                            }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف پیوست")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = tagsCsv,
                onValueChange = { tagsCsv = it },
                label = { Text("برچسب‌ها (با کاما جدا کنید)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDatePicker) {
        SolarHijriDatePickerDialog(
            initialMillis = scheduledDate ?: System.currentTimeMillis(),
            calendarSystem = state.prefs.calendarSystem,
            usePersianDigits = state.prefs.usePersianDigits,
            onDateSelected = { scheduledDate = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}
