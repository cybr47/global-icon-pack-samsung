package com.richardluo.globalIconPack.ui

import android.os.Parcel
import android.os.Parcelable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.richardluo.globalIconPack.R
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.model.IconTransform
import com.richardluo.globalIconPack.ui.components.AnimatedLoadingCircle
import com.richardluo.globalIconPack.ui.components.IconButtonWithTooltip
import com.richardluo.globalIconPack.ui.components.IconChooserSheet
import com.richardluo.globalIconPack.ui.components.ImageHolder
import com.richardluo.globalIconPack.ui.components.LazyImage
import com.richardluo.globalIconPack.ui.components.ListItem
import com.richardluo.globalIconPack.ui.components.ListItemPos
import com.richardluo.globalIconPack.ui.components.LocalBackStack
import com.richardluo.globalIconPack.ui.components.MyDropdownMenu
import com.richardluo.globalIconPack.ui.components.OneLineText
import com.richardluo.globalIconPack.ui.components.TransformSheet
import com.richardluo.globalIconPack.ui.components.WithSearch
import com.richardluo.globalIconPack.ui.components.sharedBounds
import com.richardluo.globalIconPack.ui.components.toShape
import com.richardluo.globalIconPack.ui.model.AnyCompIcon
import com.richardluo.globalIconPack.ui.model.AppCompIcon
import com.richardluo.globalIconPack.ui.model.to
import com.richardluo.globalIconPack.ui.viewModel.AppIconListVM
import com.richardluo.globalIconPack.ui.viewModel.IconChooserVM
import com.richardluo.globalIconPack.ui.viewModel.IconsHolder
import com.richardluo.globalIconPack.utils.consumable
import com.richardluo.globalIconPack.utils.getValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.parcelableCreator
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ByteArraySerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

class AppIconListPageNavKeySerializer : KSerializer<AppIconListPageNavKey> {

  override val descriptor = PrimitiveSerialDescriptor("AppIconListPageNavKey", PrimitiveKind.BYTE)

  override fun serialize(encoder: Encoder, value: AppIconListPageNavKey) {
    val parcel = Parcel.obtain()
    try {
      value.writeToParcel(parcel, 0)
      val bytes = parcel.marshall()
      encoder.encodeSerializableValue(ByteArraySerializer(), bytes)
    } finally {
      parcel.recycle()
    }
  }

  override fun deserialize(decoder: Decoder): AppIconListPageNavKey {
    val bytes = decoder.decodeSerializableValue(ByteArraySerializer())
    val parcel = Parcel.obtain()
    try {
      parcel.unmarshall(bytes, 0, bytes.size)
      parcel.setDataPosition(0)
      return parcelableCreator<AppIconListPageNavKey>().createFromParcel(parcel)
    } finally {
      parcel.recycle()
    }
  }
}

@Serializable(with = AppIconListPageNavKeySerializer::class)
@Parcelize
data class AppIconListPageNavKey(val icon: AppCompIcon) : NavKey, Parcelable

private class TabItem(val name: Int, val flow: Flow<List<AnyCompIcon>?>)

// Crash when config changes, issue:
// https://issuetracker.google.com/issues/435980400
@Composable
fun AppIconListPage(iconsHolder: IconsHolder, appIcon: AppCompIcon) {
  val vm: AppIconListVM = viewModel { AppIconListVM.initializer(iconsHolder, appIcon) }
  val iconChooser: IconChooserVM = viewModel(key = "IconsListPageIconChooser")

  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  val expandSearchBar = rememberSaveable { mutableStateOf(false) }

  val tabs = remember {
    listOf(
      TabItem(R.string.appIconList_activities, vm.activityIcons),
      TabItem(R.string.appIconList_shortcuts, vm.shortcutIcons),
    )
  }
  val pagerState = rememberPagerState(pageCount = { tabs.count() })
  val coroutineScope = rememberCoroutineScope()

  fun openChooser(compIcon: AnyCompIcon) {
    val (info, entry) = compIcon
    val packEntry = entry?.takeIf { it.entry.type != IconEntry.Type.Image }
    iconChooser.open(
      info,
      iconsHolder.currentIconPack ?: return,
      packEntry?.entry?.name,
      packEntry?.pack,
    )
  }

  val info = appIcon.info
  val entry = vm.appIconEntry.getValue()
  val compIcon = AnyCompIcon(info, entry)
  val packageName = info.componentName.packageName
  val appTransform = iconsHolder.getAppTransform(packageName)
  var showTransform by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      Column {
        WithSearch(expandSearchBar, vm.searchText) {
          TwoRowsTopAppBar(
            navigationIcon = {
              val backStack = LocalBackStack.current!!
              IconButtonWithTooltip(Icons.AutoMirrored.Outlined.ArrowBack, "Back") {
                backStack.removeLastOrNull()
              }
            },
            title = { expanded ->
              if (expanded)
                ListItem(
                  {
                    LazyImage(
                      contentDescription = info.label,
                      modifier =
                        Modifier.sharedBounds("AppIcon/$packageName").aspectRatio(1f).clickable {
                          openChooser(compIcon)
                        },
                      contentScale = ContentScale.Fit,
                      imageHolder =
                        remember(entry?.entry?.name, appTransform) {
                          iconsHolder.getImageHolder(compIcon)
                        },
                      keepLast = iconsHolder.isCustomizable,
                    )
                  },
                  {
                    OneLineText(
                      info.label,
                      modifier = Modifier.sharedBounds("AppLabel/$packageName"),
                      style = MaterialTheme.typography.headlineMedium,
                    )
                  },
                  {
                    Column {
                      OneLineText(
                        info.componentName.packageName,
                        style = MaterialTheme.typography.bodyMedium,
                      )
                      if (iconsHolder.isCustomizable)
                        FilledTonalButton(
                          onClick = { showTransform = true },
                          modifier = Modifier.height(32.dp),
                          contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
                        ) {
                          Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp))
                          Spacer(Modifier.width(8.dp))
                          Text(stringResource(R.string.transform_edit))
                        }
                    }
                  },
                  shape = null,
                  padding = PaddingValues.Zero,
                )
              else
                Row(verticalAlignment = Alignment.CenterVertically) {
                  LazyImage(
                    contentDescription = info.label,
                    modifier = Modifier.size(36.dp).clickable { openChooser(compIcon) },
                    contentScale = ContentScale.Fit,
                    imageHolder =
                      remember(entry?.entry?.name, appTransform) {
                        iconsHolder.getImageHolder(compIcon)
                      },
                    keepLast = iconsHolder.isCustomizable,
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                  OneLineText(info.label)
                }
            },
            actions = {
              IconButtonWithTooltip(Icons.Outlined.Search, stringResource(R.string.common_search)) {
                expandSearchBar.value = true
              }

              var expand by rememberSaveable { mutableStateOf(false) }
              IconButtonWithTooltip(
                Icons.Outlined.MoreVert,
                stringResource(R.string.common_moreOptions),
              ) {
                expand = !expand
              }
              MyDropdownMenu(expanded = expand, onDismissRequest = { expand = false }) {
                DropdownMenuItem(
                  leadingIcon = { Icon(Icons.Outlined.Restore, "restore default") },
                  text = { Text(stringResource(R.string.icons_restoreDefault)) },
                  onClick = {
                    iconsHolder.restoreDefault(info)
                    expand = false
                  },
                )
                DropdownMenuItem(
                  leadingIcon = { Icon(Icons.Outlined.ClearAll, "clear all") },
                  text = { Text(stringResource(R.string.icons_clearAll)) },
                  onClick = {
                    iconsHolder.clearAll(info)
                    expand = false
                  },
                )
              }
            },
            modifier = Modifier.fillMaxWidth(),
            // Room for the button below the name, with larger text as well
            expandedHeight =
              if (iconsHolder.isCustomizable) 132.dp + with(LocalDensity.current) { 56.sp.toDp() }
              else Dp.Unspecified,
            scrollBehavior = scrollBehavior,
          )
        }

        PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
          tabs.forEachIndexed { index, item ->
            Tab(
              selected = pagerState.currentPage == index,
              onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
              text = { Text(stringResource(item.name)) },
            )
          }
        }
      }
    },
  ) { contentPadding ->
    val consumablePadding = contentPadding.consumable()
    val pagePadding = consumablePadding.consumeBottom()

    HorizontalPager(
      pagerState,
      contentPadding = consumablePadding.consume(),
      beyondViewportPageCount = 0,
    ) {
      IconList(
        tabs[it].flow.getValue(null),
        pagePadding,
        iconsHolder::getAppTransform,
        iconsHolder::getImageHolder,
        ::openChooser,
      )
    }

    IconChooserSheet(
      iconChooser,
      { iconsHolder.getImageHolder(it to null) },
      allowImages = iconsHolder.isCustomizable,
      replaceIcon = iconsHolder::saveIcon,
    )

    if (showTransform)
      TransformSheet(
        info.label,
        appTransform,
        renderPreview = { iconsHolder.renderPreview(compIcon, it) },
        onSave = { iconsHolder.setAppTransform(packageName, it) },
        onClose = { showTransform = false },
      )
  }
}

@Composable
private fun IconList(
  icons: List<AnyCompIcon>?,
  contentPadding: PaddingValues,
  getAppTransform: (String) -> IconTransform,
  getImageHolder: (AnyCompIcon) -> ImageHolder,
  onClick: (AnyCompIcon) -> Unit,
) {
  AnimatedLoadingCircle(icons) { icons ->
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
      item { Spacer(Modifier.height(12.dp)) }
      itemsIndexed(icons, key = { _, it -> it.info.componentName.className }) { index, it ->
        val (info) = it
        ListItem(
          {
            LazyImage(
              contentDescription = info.label,
              modifier = Modifier.aspectRatio(1f),
              contentScale = ContentScale.Fit,
              imageHolder =
                remember(it.entry?.entry?.name, getAppTransform(info.componentName.packageName)) {
                  getImageHolder(it)
                },
              keepLast = true,
            )
          },
          { OneLineText(info.label) },
          {
            OneLineText(
              info.componentName.shortClassName.ifEmpty { info.componentName.packageName }
            )
          },
          shape = ListItemPos.from(index, icons.size).toShape(),
        ) {
          onClick(it)
        }
      }
    }
  }
}
