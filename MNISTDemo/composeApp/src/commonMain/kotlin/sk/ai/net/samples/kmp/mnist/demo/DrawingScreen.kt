package sk.ai.net.samples.kmp.mnist.demo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import sk.ainet.ui.components.LoadingIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import sk.ai.net.samples.kmp.mnist.demo.settings.ModelStatus
import androidx.compose.ui.text.font.FontWeight
import sk.ainet.clean.domain.model.ModelId
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource



@Composable
fun ModelInfoBanner(modelId: ModelId, status: ModelStatus) {
    val modelName = if (modelId == ModelId.CNN_MNIST) "CNN (Convolutional)" else "MLP (Multi-Layer Perceptron)"
    val statusColor = if (status == ModelStatus.RETRAINED) Color(0xFF4CAF50) else Color(0xFF2196F3)
    val statusText = if (status == ModelStatus.RETRAINED) "Custom Trained" else "GGUF Pretrained"

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Active Model",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                )
                Text(
                    text = modelName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            
            Surface(
                color = statusColor.copy(alpha = 0.1f),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun DrawingScreen() {
    val viewModel = remember { DrawingScreenViewModel() }

    // Load the model automatically when the screen is first displayed or when model changes
    LaunchedEffect(viewModel.selectedModelId) {
        viewModel.loadModel()
    }

    // Animation for loading state
    val infiniteTransition = rememberInfiniteTransition()
    val loadingAlpha = infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        )
    )

    val image = if (viewModel.selectedImageIndex != -1) {
        imageResource(IMAGE_RESOURCES[viewModel.selectedImageIndex])
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Active Model Information Banner
            ModelInfoBanner(viewModel.selectedModelId, viewModel.selectedModelStatus)

            // Main content area with card-based UI
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (viewModel.isChooseImageMode) {
                        ChooseImagePanel(
                            modifier = Modifier.fillMaxSize(),
                            imageResources = IMAGE_RESOURCES,
                            selectedImageIndex = viewModel.selectedImageIndex,
                            onImageSelected = { viewModel.selectImage(it) }
                        )
                    } else {
                        DrawingPanel(
                            onDragStart = { offset ->
                                viewModel.onDragStart(offset)
                            },
                            onDrag = { pointerInputChange, offset ->
                                viewModel.onDrag(pointerInputChange, offset)
                            },
                            onDragEnd = {
                                viewModel.onDragEnd()
                            },
                            onDraw = {
                                viewModel.paths.forEach { drawPath(path = it, color = Color.Black, style = Stroke(10f)) }

                                if (viewModel.currentPath != null && viewModel.currentPathRef > 0) {
                                    drawPath(path = viewModel.currentPath!!, color = Color.Black, style = Stroke(10f))
                                }
                            },
                        )
                    }

                    // Loading overlay
                    if (!viewModel.isModelLoaded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x80000000)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                LoadingIndicator(
                                    modifier = Modifier
                                        .alpha(loadingAlpha.value),
                                    size = 60.dp
                                )
                                Text(
                                    text = "Loading model...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            val coroutineScope = rememberCoroutineScope()
            val density = LocalDensity.current

            ButtonsPanel(
                isChooseImage = viewModel.isChooseImageMode,
                isModelLoaded = viewModel.isModelLoaded,
                classificationResult = viewModel.classificationResult,
                onLoadModel = {
                    coroutineScope.launch {
                        viewModel.loadModel()
                    }
                },
                onSwitchMode = {
                    viewModel.switchMode()
                },
                onClearCanvas = {
                    viewModel.clearCanvas()
                },
                onClassify = {
                    val grayScaledImage = if (viewModel.isChooseImageMode) {
                        image?.let {
                            createGrayScale28To28Image(it)
                        }
                    } else {
                        val w = with(density) { 300.dp.toPx().toInt() }
                        val h = with(density) { 300.dp.toPx().toInt() }
                        createGrayScale28To28Image(viewModel.paths, w, h)
                    }

                    if (grayScaledImage != null) viewModel.classify(grayScaledImage)
                },
            )
        }
    }
}

@Composable
fun ChooseImagePanel(
    modifier: Modifier,
    imageResources: List<DrawableResource>,
    selectedImageIndex: Int,
    onImageSelected: (Int) -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Select a sample digit image",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(5), // 5 columns in the grid
            modifier = Modifier.fillMaxSize(),
            content = {
                items(imageResources.size) { index ->
                    Card(
                        modifier = Modifier
                            .padding(4.dp)
                            .size(56.dp)
                            .clickable {
                                onImageSelected.invoke(index)
                            },
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = if (selectedImageIndex == index) 8.dp else 2.dp
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedImageIndex == index) 
                                MaterialTheme.colorScheme.primaryContainer 
                            else 
                                MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(imageResources[index]),
                                contentDescription = "Sample digit image ${index + 1}",
                                modifier = Modifier
                                    .size(40.dp)
                                    .padding(4.dp)
                            )
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun DrawingPanel(
    onDragStart: (Offset) -> Unit,
    onDrag: (PointerInputChange, Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDraw: DrawScope.() -> Unit,
) {
    Card(
        modifier = Modifier
            .width(300.dp)
            .height(300.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = onDragStart,
                            onDrag = onDrag,
                            onDragEnd = onDragEnd
                        )
                    },
                onDraw = onDraw
            )
        }
    }
}

@Composable
fun ButtonsPanel(
    isChooseImage: Boolean,
    isModelLoaded: Boolean,
    classificationResult: String?,
    onLoadModel: () -> Unit,
    onSwitchMode: () -> Unit,
    onClearCanvas: () -> Unit,
    onClassify: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // FAB Row with modern design
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Switch Mode Button
            FloatingActionButton(
                onClick = onSwitchMode,
                containerColor = if (isChooseImage) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
            ) {
                Text(
                    text = if (isChooseImage) "Select" else "Images",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Load Model or Classify Button
            if (!isModelLoaded) {
                FloatingActionButton(
                    onClick = onLoadModel,
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Load",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                FloatingActionButton(
                    onClick = onClassify,
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Classify",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Clear Canvas Button
            FloatingActionButton(
                onClick = onClearCanvas,
                containerColor = MaterialTheme.colorScheme.error
            ) {
                Text(
                    text = "Clear",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Result display with fixed height to prevent layout jumps
        Box(
            modifier = Modifier
                .height(80.dp)  // Fixed height container
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            // Only show the card when there's a result
            if (classificationResult != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.8f),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = classificationResult,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(16.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
