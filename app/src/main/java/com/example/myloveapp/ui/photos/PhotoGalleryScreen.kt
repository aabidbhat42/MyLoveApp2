package com.example.myloveapp.ui.photos

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.text.SimpleDateFormat
import java.util.*

/**
 * Main photo gallery screen - "Us" tab
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoGalleryScreen(
    viewModel: PhotoMemoriesViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.error, uiState.successMessage) {
        val message = uiState.error ?: uiState.successMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            if (uiState.error != null) {
                viewModel.clearError()
            } else {
                viewModel.clearSuccessMessage()
            }
        }
    }

    var showAddPhotoDialog by remember { mutableStateOf(false) }
    var selectedPhoto by remember { mutableStateOf<com.example.myloveapp.data.models.PhotoMemory?>(null) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    
    // Photo picker launcher
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedUri = it
            showAddPhotoDialog = true
        }
    }
    
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Our Memories 💕") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("← Back")
                    }
                },
                actions = {
                    IconButton(onClick = { imagePicker.launch("image/*") }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Photo")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { imagePicker.launch("image/*") },
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Photo")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(8.dp)
        ) {
            if (uiState.photos.isEmpty()) {
                // Empty state
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("📷", fontSize = 64.sp)
                        Text(
                            text = "No memories yet",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Add your first photo to start building our gallery",
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                // Photo grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(uiState.photos) { photo ->
                        PhotoThumbnail(
                            photo = photo,
                            viewModel = viewModel,
                            onClick = { selectedPhoto = photo }
                        )
                    }
                }
            }
        }
        
        // Add photo dialog
        if (showAddPhotoDialog && selectedUri != null) {
            AddPhotoDialog(
                uri = selectedUri!!,
                viewModel = viewModel,
                onDismiss = { 
                    showAddPhotoDialog = false
                    selectedUri = null
                }
            )
        }
        
        // View photo dialog
        selectedPhoto?.let { photo ->
            ViewPhotoDialog(
                photo = photo,
                viewModel = viewModel,
                onDismiss = { selectedPhoto = null },
                onDelete = {
                    viewModel.deletePhoto(photo)
                    selectedPhoto = null
                }
            )
        }
        
    }
}

/**
 * Photo thumbnail in grid
 */
@Composable
fun PhotoThumbnail(
    photo: com.example.myloveapp.data.models.PhotoMemory,
    viewModel: PhotoMemoriesViewModel,
    onClick: () -> Unit
) {
    val bitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = photo.fileName
    ) {
        value = withContext(Dispatchers.IO) {
            viewModel.getPhotoThumbnailBitmap(photo.fileName)
        }
    }
    
    val loadedBitmap = bitmap

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.aspectRatio(1f)
    ) {
        if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap.asImageBitmap(),
                contentDescription = photo.caption.takeIf { it.isNotEmpty() } ?: "Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("📷", fontSize = 32.sp)
            }
        }
    }
}

/**
 * Dialog for adding a new photo
 */
@Composable
fun AddPhotoDialog(
    uri: Uri,
    viewModel: PhotoMemoriesViewModel,
    onDismiss: () -> Unit
) {
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Memory") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Love note or caption") },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Remember this day? I still do 💕") }
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location/Occasion (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("e.g., Our first date") }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    viewModel.addPhoto(uri, caption, location.takeIf { it.isNotEmpty() })
                    onDismiss()
                },
                enabled = caption.isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dialog for viewing a photo with details
 */
@Composable
fun ViewPhotoDialog(
    photo: com.example.myloveapp.data.models.PhotoMemory,
    viewModel: PhotoMemoriesViewModel,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val bitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = photo.fileName
    ) {
        value = withContext(Dispatchers.IO) {
            viewModel.getPhotoBitmap(photo.fileName)
        }
    }
    val loadedBitmap = bitmap
    val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    var editingCaption by remember { mutableStateOf(false) }
    var newCaption by remember { mutableStateOf(photo.caption) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Memory") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (loadedBitmap != null) {
                    Image(
                        bitmap = loadedBitmap.asImageBitmap(),
                        contentDescription = photo.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    )
                }
                
                if (editingCaption) {
                    OutlinedTextField(
                        value = newCaption,
                        onValueChange = { newCaption = it },
                        label = { Text("Caption") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                } else {
                    if (photo.caption.isNotEmpty()) {
                        Text(
                            text = photo.caption,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                Text(
                    text = dateFormat.format(Date(photo.dateAdded)),
                    fontSize = 12.sp,
                    color = androidx.compose.ui.graphics.Color.Gray
                )
                
                photo.location?.let {
                    Text(
                        text = "📍 $it",
                        fontSize = 12.sp,
                        color = androidx.compose.ui.graphics.Color.Gray
                    )
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (editingCaption) {
                    TextButton(
                        onClick = {
                            viewModel.updatePhotoCaption(photo, newCaption)
                            editingCaption = false
                        }
                    ) {
                        Text("Save")
                    }
                } else {
                    TextButton(onClick = { editingCaption = true }) {
                        Text("Edit")
                    }
                }
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

