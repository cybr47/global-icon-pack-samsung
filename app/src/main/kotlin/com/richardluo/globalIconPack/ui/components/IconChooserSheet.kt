package com.richardluo.globalIconPack.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SearchBarDefaults.inputFieldShape
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.richardluo.globalIconPack.R
import com.richardluo.globalIconPack.SHAPE_ONLY_PACK
import com.richardluo.globalIconPack.ui.model.CompInfo
import com.richardluo.globalIconPack.ui.model.OriginalIcon
import com.richardluo.globalIconPack.ui.model.VariantIcon
import com.richardluo.globalIconPack.ui.model.VariantPackIcon
import com.richardluo.globalIconPack.ui.repo.IconPackApps
import com.richardluo.globalIconPack.ui.viewModel.IconChooserVM
import com.richardluo.globalIconPack.ui.viewModel.emptyImageHolder
import com.richardluo.globalIconPack.utils.getValue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.zhanghai.compose.preference.Preference

@SuppressLint("LocalContextGetResourceValueCall")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconChooserSheet(
  vm: IconChooserVM = viewModel(),
  getOriginalIconImageHolder: (CompInfo) -> ImageHolder,
  /** Samsung fork: offer images of the user as well */
  allowImages: Boolean = false,
  replaceIcon: (CompInfo, VariantIcon) -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberBottomSheetState(SheetValue.Hidden)
  val scope = rememberCoroutineScope()

  fun onDismissRequest() {
    vm.variantSheet = false
    vm.searchText.clearText()
  }

  // The app may have been restarted while the picker was open, so these are always there
  fun onImagePicked(uri: Uri?) {
    uri ?: return
    scope.launch {
      val icon = vm.importImage(uri) ?: return@launch
      replaceIcon(vm.compInfo ?: return@launch, icon)
      sheetState.hide()
      onDismissRequest()
    }
  }
  val galleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), ::onImagePicked)
  val fileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), ::onImagePicked)

  if (!vm.variantSheet) return

  ModalBottomSheet(sheetState = sheetState, onDismissRequest = ::onDismissRequest) {
    val expandedScrollConnection = remember { ExpandedScrollConnection() }
    val packDialogState = rememberSaveable { mutableStateOf(false) }
    // There is no icon pack to start with in shape only mode
    LaunchedEffect(Unit) { if (vm.iconPack?.pack == SHAPE_ONLY_PACK) packDialogState.value = true }
    val imageDialogState = rememberSaveable { mutableStateOf(false) }
    val optionDialogState = remember { mutableStateOf(false) }
    val selectedIcon = remember { mutableStateOf<VariantIcon?>(null) }

    fun replaceAsNormalIcon(icon: VariantIcon) {
      replaceIcon(vm.compInfo ?: return, icon)
      scope.launch {
        sheetState.hide()
        onDismissRequest()
      }
    }

    fun replaceAsCalendarIcon(icon: VariantIcon) {
      try {
        replaceIcon(vm.compInfo ?: return, vm.asCalendarEntry(icon))
        scope.launch {
          sheetState.hide()
          onDismissRequest()
        }
      } catch (_: IconChooserVM.NotCalendarEntryException) {
        Toast.makeText(
            context,
            context.getString(R.string.iconChooser_warn_notCalendarIcon),
            Toast.LENGTH_LONG,
          )
          .show()
      }
    }

    fun LazyGridScope.variantIconTitle(text: String, expandState: MutableState<Boolean>? = null) {
      item(span = { GridItemSpan(maxLineSpan) }, contentType = "Title") {
        if (expandState != null) {
          var isExpanded by expandState
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { isExpanded = !isExpanded },
          ) {
            Text(
              text,
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.padding(vertical = 6.dp, horizontal = 12.dp),
            )
            Icon(
              imageVector =
                if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
              contentDescription = "Expand",
            )
          }
        } else {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text,
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.padding(vertical = 6.dp, horizontal = 12.dp),
            )
          }
        }
      }
    }

    fun LazyGridScope.variantIconItems(icons: List<VariantIcon>) {
      items(icons) { icon ->
        AppIcon(
          when (icon) {
            is OriginalIcon -> stringResource(R.string.iconChooser_originalIcon)
            is VariantPackIcon -> icon.entry.name
            else -> ""
          },
          imageHolder =
            remember(icon) {
              when (icon) {
                is OriginalIcon -> vm.compInfo?.let { getOriginalIconImageHolder(it) }
                is VariantPackIcon -> vm.getImageHolder(icon)
                else -> null
              } ?: emptyImageHolder
            },
          onLongClick = {
            selectedIcon.value = icon
            optionDialogState.value = true
          },
          onClick = { replaceAsNormalIcon(icon) },
        )
      }
    }

    fun LazyGridScope.ownImageItem() {
      if (allowImages)
        item(contentType = "OwnImage") {
          OwnImageItem(stringResource(R.string.iconChooser_ownImage)) {
            imageDialogState.value = true
          }
        }
    }

    Box(modifier = Modifier.nestedScroll(expandedScrollConnection).clearFocusOnScroll()) {
      val searchBarHeight = 72.dp

      if (vm.searchText.text.isEmpty()) {
        val icons = vm.icons.getValue()
        val suggestIcons = vm.suggestIcons.getValue()
        val expandState = rememberSaveable { mutableStateOf(false) }

        ScrollIndicator(
          state = rememberLazyGridState(),
          radius = 24f,
          shape = MaterialTheme.shapes.large,
        ) { gridState ->
          if (icons != null && suggestIcons != null)
            LazyVerticalGrid(
              state = gridState,
              modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
              columns = GridCells.Adaptive(minSize = 74.dp),
              contentPadding = PaddingValues(top = searchBarHeight),
            ) {
              val shrinkSize = gridState.layoutInfo.maxSpan * 2
              if (suggestIcons.size > shrinkSize) {
                variantIconTitle(
                  context.getString(R.string.iconChooser_suggestedIcons),
                  expandState,
                )
                variantIconItems(
                  if (expandState.value) suggestIcons
                  else suggestIcons.take(
                      // Leave room for the own image. The size is 0 before the first layout
                      if (allowImages) (shrinkSize - 1).coerceAtLeast(0) else shrinkSize
                    )
                )
                ownImageItem()
              } else {
                variantIconTitle(context.getString(R.string.iconChooser_suggestedIcons))
                variantIconItems(suggestIcons)
                ownImageItem()
              }

              variantIconTitle(context.getString(R.string.iconChooser_allIcons))
              variantIconItems(icons)
            }
          else Loading(Modifier.padding(top = searchBarHeight))
        }
      } else {
        val filteredIcons = vm.filteredIcons.getValue()
        ScrollIndicator(
          state = rememberLazyGridState(),
          radius = 24f,
          shape = MaterialTheme.shapes.large,
        ) { gridState ->
          if (filteredIcons != null)
            LazyVerticalGrid(
              state = gridState,
              modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
              columns = GridCells.Adaptive(minSize = 74.dp),
              contentPadding = PaddingValues(top = searchBarHeight),
            ) {
              variantIconItems(filteredIcons)
            }
          else Loading(Modifier.padding(top = searchBarHeight))
        }
      }

      val focusRequester = remember { FocusRequester() }
      AnimatedContent(
        expandedScrollConnection.expanded,
        modifier = Modifier.padding(vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (it)
          RoundSearchBar(
            vm.searchText,
            stringResource(R.string.common_search),
            modifier = Modifier.shadow(6.dp, inputFieldShape).focusRequester(focusRequester),
            trailingIcon = {
              IconButtonWithTooltip(Icons.Outlined.FilterList, "By pack", IconButtonStyle.None) {
                packDialogState.value = true
              }
            },
          ) {
            Icon(Icons.Outlined.Search, "Search")
          }
        else
          FloatingActionButton(
            {
              expandedScrollConnection.expanded = true
              scope.launch {
                delay(100.milliseconds)
                focusRequester.requestFocus()
              }
            },
            Modifier.padding(horizontal = 12.dp),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Icon(Icons.Outlined.Search, "Search")
          }
      }
    }

    LazyListDialog(
      packDialogState,
      title = {
        if (allowImages)
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.general_iconPack), Modifier.weight(1f))
            // This is the first thing to show up in shape only mode
            TextButton({
              packDialogState.value = false
              imageDialogState.value = true
            }) {
              Text(stringResource(R.string.iconChooser_ownImage))
            }
          }
        else Text(stringResource(R.string.general_iconPack))
      },
      value = IconPackApps.flow.collectAsState(null).value?.toList(),
      key = { _, it -> it.first },
      focusItem = { it.first == vm.iconPack?.pack },
    ) { pos, item, dismiss ->
      IconPackItem(item.first, item.second, item.first == vm.iconPack?.pack, pos.toShape()) {
        vm.setPack(item.first)
        dismiss()
      }
    }

    class Option(val icon: ImageVector?, val name: String, val onClick: (VariantIcon) -> Unit)

    ProvideMyPreferenceTheme {
      class ImageSource(val icon: ImageVector, val name: String, val summary: String, val open: () -> Unit)
      LazyListDialog(
        imageDialogState,
        title = { Text(stringResource(R.string.iconChooser_ownImage)) },
        value =
          listOf(
            ImageSource(
              Icons.Outlined.PhotoLibrary,
              stringResource(R.string.iconChooser_gallery),
              stringResource(R.string.iconChooser_gallery_summary),
            ) {
              galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            ImageSource(
              Icons.Outlined.FolderOpen,
              stringResource(R.string.iconChooser_files),
              stringResource(R.string.iconChooser_files_summary),
            ) {
              // File managers disagree about the type of SVG and XML files
              fileLauncher.launch(
                arrayOf("image/*", "text/xml", "application/xml", "application/octet-stream")
              )
            },
          ),
      ) { pos, source, dismiss ->
        Preference(
          modifier =
            Modifier.padding(listItemPadding)
              .clip(pos.toShape())
              .background(MaterialTheme.colorScheme.surfaceContainerLow),
          icon = { Icon(source.icon, source.name) },
          title = { Text(source.name) },
          summary = { Text(source.summary) },
        ) {
          dismiss()
          runCatching { source.open() }
            .onFailure { Toast.makeText(context, it.toString(), Toast.LENGTH_LONG).show() }
        }
      }

      LazyListDialog(
        optionDialogState,
        title = { Text(stringResource(R.string.common_options)) },
        value =
          listOf(
            Option(
              Icons.Outlined.Circle,
              stringResource(R.string.iconChooser_asNormalIcon),
              ::replaceAsNormalIcon,
            ),
            Option(
              Icons.Outlined.CalendarMonth,
              stringResource(R.string.iconChooser_asCalendarIcon),
              ::replaceAsCalendarIcon,
            ),
          ),
      ) { pos, option, dismiss ->
        Preference(
          modifier =
            Modifier.padding(listItemPadding)
              .clip(pos.toShape())
              .background(MaterialTheme.colorScheme.surfaceContainerLow),
          icon = { option.icon?.let { Icon(it, option.name) } },
          title = { Text(option.name) },
        ) {
          option.onClick(selectedIcon.value ?: return@Preference)
          dismiss()
        }
      }
    }
  }
}

/** Looks like an [AppIcon] */
@Composable
private fun OwnImageItem(label: String, onClick: () -> Unit) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier.clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .fillMaxWidth()
        .padding(vertical = 8.dp, horizontal = 4.dp),
  ) {
    Box(
      Modifier.padding(horizontal = 8.dp)
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Outlined.AddPhotoAlternate, null)
    }
    Spacer(Modifier.height(12.dp))
    Text(
      label,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      style = MaterialTheme.typography.bodyMedium,
      maxLines = 2,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun Loading(modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LoadingCircle(modifier = Modifier.fillMaxWidth().height(128.dp))
  }
}
