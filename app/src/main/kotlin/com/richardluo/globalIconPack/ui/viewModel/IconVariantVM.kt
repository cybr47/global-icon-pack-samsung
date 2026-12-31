package com.richardluo.globalIconPack.ui.viewModel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.Xml
import android.widget.Toast
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import com.richardluo.globalIconPack.Pref
import com.richardluo.globalIconPack.R
import com.richardluo.globalIconPack.activePack
import com.richardluo.globalIconPack.get
import com.richardluo.globalIconPack.iconPack.IconPackDB
import com.richardluo.globalIconPack.iconPack.IconPackDB.GetAllIconsCol
import com.richardluo.globalIconPack.iconPack.IconPackDB.GetIconCol
import com.richardluo.globalIconPack.iconPack.getBlob
import com.richardluo.globalIconPack.iconPack.getInt
import com.richardluo.globalIconPack.iconPack.getString
import com.richardluo.globalIconPack.iconPack.model.CalendarIconEntry
import com.richardluo.globalIconPack.iconPack.model.FallbackSettings
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.model.IconFallback
import com.richardluo.globalIconPack.iconPack.model.IconPackConfig
import com.richardluo.globalIconPack.iconPack.model.IconTransform
import com.richardluo.globalIconPack.iconPack.model.ImageIconEntry
import com.richardluo.globalIconPack.iconPack.model.NormalIconEntry
import com.richardluo.globalIconPack.iconPack.model.defaultIconPackConfig
import com.richardluo.globalIconPack.iconPack.model.getAppTransforms
import com.richardluo.globalIconPack.iconPack.model.setAppTransforms
import com.richardluo.globalIconPack.iconPack.useEachRow
import com.richardluo.globalIconPack.iconPack.useFirstRow
import com.richardluo.globalIconPack.iconPack.useMapToArray
import com.richardluo.globalIconPack.ui.components.ImageHolder
import com.richardluo.globalIconPack.ui.model.AnyCompIcon
import com.richardluo.globalIconPack.ui.model.AppCompInfo
import com.richardluo.globalIconPack.ui.model.CompInfo
import com.richardluo.globalIconPack.ui.model.IconEntryWithPack
import com.richardluo.globalIconPack.ui.model.OriginalIcon
import com.richardluo.globalIconPack.ui.model.VariantIcon
import com.richardluo.globalIconPack.ui.model.VariantImageIcon
import com.richardluo.globalIconPack.ui.model.VariantPackIcon
import com.richardluo.globalIconPack.ui.model.to
import com.richardluo.globalIconPack.ui.repo.Apps
import com.richardluo.globalIconPack.utils.AppPreference
import com.richardluo.globalIconPack.utils.ContextVM
import com.richardluo.globalIconPack.utils.ILoadable
import com.richardluo.globalIconPack.utils.Loadable
import com.richardluo.globalIconPack.utils.Logger.TAG
import com.richardluo.globalIconPack.utils.SingletonManager.get
import com.richardluo.globalIconPack.utils.WorldPreference
import com.richardluo.globalIconPack.utils.get
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.ifNotEmpty
import com.richardluo.globalIconPack.utils.map
import com.richardluo.globalIconPack.utils.runCatchingToast
import com.richardluo.globalIconPack.utils.unflattenFromString
import java.io.OutputStreamWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

class IconVariantVM(context: Application) :
  ContextVM(context), IAppsFilter by AppsFilter(), IconsHolder, ILoadable by Loadable() {
  private val iconPackCache by get { createIconPackCacheWithThemeAware(context) }
  private val iconCache by get { createIconCacheWithThemeAware(context) }
  private val fallbackIconCache = IconCache(context)
  private val iconPackDB by get { IconPackDB(context) }

  val iconPack = iconPackCache[WorldPreference.getInApp().activePack()]
  val pack
    get() = iconPack.pack

  override val currentIconPack
    get() = iconPack

  private val iconFallback =
    iconPackDB
      .getFallbackSettings(pack)
      .useFirstRow { FallbackSettings.from(it.getBlob(0)) }
      ?.let { IconFallback(it, iconPack::getIcon, defaultIconPackConfig) }
      ?.orNullIfEmpty()
  private val iconPackConfig = IconPackConfig(WorldPreference.getInApp())
  private val shapesPackIcons = iconPackConfig.shapeOnly || iconPackConfig.shapesPackIcons

  override val isCustomizable = true

  private val appTransforms =
    mutableStateMapOf<String, IconTransform>().apply {
      runCatching { AppPreference.getInApp().getAppTransforms(pack) }
        .getOrNull { Log.e(TAG, "", it) }
        ?.let { putAll(it) }
    }

  override fun getAppTransform(packageName: String) = appTransforms[packageName] ?: IconTransform.NONE

  override fun setAppTransform(packageName: String, transform: IconTransform) {
    if (transform == IconTransform.NONE) appTransforms.remove(packageName)
    else appTransforms[packageName] = transform
    saveAppTransforms()
  }

  override suspend fun renderPreview(compIcon: AnyCompIcon, transform: IconTransform) =
    fallbackIconCache.renderPreview(
      compIcon.info,
      compIcon.entry,
      iconFallback,
      iconPack,
      iconPackConfig,
      transform,
    )

  private fun saveAppTransforms() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) {
        synchronized(appTransforms) {
          AppPreference.getInApp().setAppTransforms(pack, appTransforms.toMap())
        }
      }
    }
  }

  override val updateFlow: Flow<*> = iconPackDB.iconsUpdateFlow

  private val icons =
    combine(Apps.flow, updateFlow) { apps, _ ->
        apps.map {
          it.zip(getIconEntry(it.map { it.componentName })) { info, entry -> info to entry }
        }
      }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  val filteredIcons =
    createFilteredIconsFlow(icons).stateIn(viewModelScope, SharingStarted.Eagerly, null)

  val modified =
    iconPackDB.modifiedUpdateFlow
      .map { iconPackDB.isPackModified(pack) }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.Lazily, false)

  init {
    fallbackIconCache.registerClearOnThemeChange()
    updateFlow
      .onEach { runCatchingToast(context) { iconPackDB.syncOverridePacks(pack) } }
      .flowOn(Dispatchers.IO)
      .launchIn(viewModelScope)
  }

  override fun onCleared() {
    fallbackIconCache.unregisterClearOnThemeChange()
  }

  fun getIconEntry(cnList: List<ComponentName>) =
    iconPackDB
      .getIcon(pack, cnList, false)
      .useMapToArray(cnList.size) { _, c ->
        val entry = IconEntry.from(c.getBlob(GetIconCol.Entry))
        val pack = c.getString(GetIconCol.Pack)
        val id = c.getInt(GetIconCol.Id).takeIf { it != 0 }
        val iconPack =
          if (pack.isEmpty()) iconPack
          else runCatching { iconPackCache[pack] }.getOrNull { Log.w(TAG, "$pack is gone", it) }
        iconPack?.makeValidEntry(entry, id)?.let { IconEntryWithPack(it, iconPack) }
      }
      .asList()

  override fun mapIconEntry(cnList: List<ComponentName>) = getIconEntry(cnList)

  override fun getImageHolder(compIcon: AnyCompIcon): ImageHolder =
    object : ImageHolder {
      private val transform = getAppTransform(compIcon.info.componentName.packageName)

      override fun getImage(): ImageBitmap? =
        if (compIcon.entry != null && shapesPackIcons)
          fallbackIconCache.getShapedPackIcon(compIcon.entry, transform)
        else if (compIcon.entry != null) iconCache.getPackIcon(compIcon.entry.entry, compIcon.entry.pack, transform)
        else fallbackIconCache.getFallbackIcon(compIcon.info, iconPack, transform)

      override suspend fun loadImage(): ImageBitmap =
        if (compIcon.entry != null && shapesPackIcons)
          fallbackIconCache.loadShapedPackIcon(compIcon.entry, iconPackConfig, transform)
        else if (compIcon.entry != null) iconCache.loadPackIcon(compIcon.entry.entry, compIcon.entry.pack, transform)
        else
          fallbackIconCache.loadFallbackIcon(
            compIcon.info,
            iconFallback,
            iconPack,
            iconPackConfig,
            transform,
          )
    }

  fun restoreDefault() {
    appTransforms.clear()
    saveAppTransforms()
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) { iconPackDB.restorePack(iconPack) }
    }
  }

  override fun restoreDefault(info: AppCompInfo) {
    setAppTransform(info.componentName.packageName, IconTransform.NONE)
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) {
        val packageName = info.componentName.packageName
        iconPackDB.restorePackForPackage(iconPack, packageName)
        // Shortcuts
        iconPackDB.restorePackForPackage(iconPack, "$packageName@")
      }
    }
  }

  override fun clearAll(info: AppCompInfo) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) {
        val packageName = info.componentName.packageName
        iconPackDB.clearPackage(iconPack, packageName)
        // Shortcuts
        iconPackDB.clearPackage(iconPack, "$packageName@")
      }
    }
  }

  fun flipModified() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) { iconPackDB.setPackModified(pack, !modified.value) }
    }
  }

  override fun saveIcon(info: CompInfo, icon: VariantIcon) {
    val cn = info.componentName
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) {
        when (icon) {
          is OriginalIcon -> iconPackDB.deleteIcon(pack, cn)
          is VariantPackIcon -> iconPackDB.insertOrUpdateIcon(pack, cn, icon.entry, icon.pack)
          is VariantImageIcon -> iconPackDB.insertOrUpdateIcon(pack, cn, icon.entry, iconPack)
        }
      }
    }
  }

  fun autoFill(packs: List<String>) {
    if (packs.isEmpty()) return
    launchLoading(viewModelScope) {
      val iconPacks = packs.map { iconPackCache[it] }
      icons.first()?.forEach { icons ->
        icons.forEach { (info, entry) ->
          if (entry != null) return@forEach
          val cn = info.componentName
          iconPacks.firstNotNullOfOrNull { iconPack ->
            iconPack.getIconEntry(cn)?.also {
              iconPackDB.insertOrUpdateIcon(pack, cn, it, iconPack)
            }
          }
        }
      }
    }
  }

  fun export(uri: Uri) =
    launchLoading(viewModelScope) {
      runCatchingToast(context) {
        val xml = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?><resources>\n")
        iconPackDB.getAllIcons(pack, Apps.getAllWithShortcuts()).useEachRow { c ->
          val entry = IconEntry.from(c.getBlob(GetAllIconsCol.Entry))
          val cn =
            ComponentName(
                c.getString(GetAllIconsCol.PackageName),
                c.getString(GetAllIconsCol.ClassName),
              )
              .flattenToString()
          val name = entry.name
          val pack = c.getString(GetAllIconsCol.Pack)
          when (entry.type) {
            IconEntry.Type.Normal ->
              xml.append(
                "<item component=\"$cn\" drawable=\"$name\"${pack.ifNotEmpty { " pack=\"$it\"" }}/>\n"
              )
            IconEntry.Type.Calendar ->
              xml.append(
                "<calendar component=\"$cn\" prefix=\"$name\"${pack.ifNotEmpty { " pack=\"$it\"" }}/>\n"
              )
            IconEntry.Type.Image ->
              (entry as? ImageIconEntry)?.let {
                val data = Base64.encodeToString(it.image, Base64.NO_WRAP)
                xml.append("<image component=\"$cn\" opaque=\"${it.opaque}\" data=\"$data\"/>\n")
              }
            // Can not handle entries of other types
            else -> {}
          }
        }
        appTransforms.toMap().forEach { (app, transform) ->
          xml.append(
            "<appTransform package=\"$app\" scale=\"${transform.scale}\" rotation=\"${transform.rotation}\"" +
              " offsetX=\"${transform.offsetX}\" offsetY=\"${transform.offsetY}\"/>\n"
          )
        }
        OutputStreamWriter(context.contentResolver.openOutputStream(uri, "wt")).use {
          it.write(xml.append("</resources>\n").toString())
        }
        withContext(Dispatchers.Main) {
          Toast.makeText(context, R.string.iconVariant_info_exported, Toast.LENGTH_LONG).show()
        }
      }
    }

  fun import(uri: Uri) =
    launchLoading(viewModelScope) {
      runCatchingToast(context) {
        val importedTransforms = mutableMapOf<String, IconTransform>()
        context.contentResolver.openInputStream(uri).use {
          val parser = XmlPullParserFactory.newInstance().newPullParser()
          parser.setInput(it, Xml.Encoding.UTF_8.toString())
          iconPackDB.transaction {
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
              if (parser.eventType != XmlPullParser.START_TAG) continue
              // Version 0.9.0 exported only the scale
              if (parser.name == "appTransform" || parser.name == "appScale") {
                val transform =
                  IconTransform.of(
                    parser["scale"] ?: parser["factor"],
                    parser["rotation"],
                    parser["offsetX"],
                    parser["offsetY"],
                  )
                parser["package"]?.let { app -> transform?.let { importedTransforms[app] = it } }
                continue
              }
              val cn = parser["component"]?.let { unflattenFromString(it) } ?: continue
              val entry =
                when (parser.name) {
                  "item" -> NormalIconEntry(parser["drawable"] ?: continue)
                  "calendar" -> CalendarIconEntry(parser["prefix"] ?: continue)
                  "image" ->
                    ImageIconEntry(
                      Base64.decode(parser["data"] ?: continue, Base64.DEFAULT),
                      parser["opaque"].toBoolean(),
                    )
                  else -> continue
                }
              insertOrUpdateIcon(
                pack,
                cn,
                entry,
                parser["pack"]?.let { iconPackCache[it] } ?: iconPack,
              )
            }
          }
        }
        if (importedTransforms.isNotEmpty()) {
          appTransforms.putAll(importedTransforms)
          saveAppTransforms()
        }
        withContext(Dispatchers.Main) {
          Toast.makeText(context, R.string.iconVariant_info_imported, Toast.LENGTH_LONG).show()
        }
      }
    }
}
