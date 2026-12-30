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
import com.richardluo.globalIconPack.iconPack.model.APP_SCALE_RANGE
import com.richardluo.globalIconPack.iconPack.model.CalendarIconEntry
import com.richardluo.globalIconPack.iconPack.model.FallbackSettings
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.model.IconFallback
import com.richardluo.globalIconPack.iconPack.model.IconPackConfig
import com.richardluo.globalIconPack.iconPack.model.ImageIconEntry
import com.richardluo.globalIconPack.iconPack.model.NormalIconEntry
import com.richardluo.globalIconPack.iconPack.model.defaultIconPackConfig
import com.richardluo.globalIconPack.iconPack.model.getAppScales
import com.richardluo.globalIconPack.iconPack.model.setAppScales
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

  private val appScales =
    mutableStateMapOf<String, Float>().apply {
      runCatching { AppPreference.getInApp().getAppScales(pack) }
        .getOrNull { Log.e(TAG, "", it) }
        ?.let { putAll(it) }
    }

  override fun getAppScale(packageName: String) = appScales[packageName] ?: 1f

  override fun setAppScale(packageName: String, scale: Float, save: Boolean) {
    if (scale == 1f) appScales.remove(packageName) else appScales[packageName] = scale
    if (save) saveAppScales()
  }

  private fun saveAppScales() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) {
        synchronized(appScales) {
          AppPreference.getInApp().setAppScales(pack, appScales.toMap())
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
      private val scale = getAppScale(compIcon.info.componentName.packageName)

      override fun getImage(): ImageBitmap? =
        if (compIcon.entry != null && shapesPackIcons)
          fallbackIconCache.getShapedPackIcon(compIcon.entry, scale)
        else if (compIcon.entry != null) iconCache.getPackIcon(compIcon.entry.entry, compIcon.entry.pack, scale)
        else fallbackIconCache.getFallbackIcon(compIcon.info, iconPack, scale)

      override suspend fun loadImage(): ImageBitmap =
        if (compIcon.entry != null && shapesPackIcons)
          fallbackIconCache.loadShapedPackIcon(compIcon.entry, iconPackConfig, scale)
        else if (compIcon.entry != null) iconCache.loadPackIcon(compIcon.entry.entry, compIcon.entry.pack, scale)
        else
          fallbackIconCache.loadFallbackIcon(
            compIcon.info,
            iconFallback,
            iconPack,
            iconPackConfig,
            scale,
          )
    }

  fun restoreDefault() {
    appScales.clear()
    saveAppScales()
    viewModelScope.launch(Dispatchers.IO) {
      runCatchingToast(context) { iconPackDB.restorePack(iconPack) }
    }
  }

  override fun restoreDefault(info: AppCompInfo) {
    setAppScale(info.componentName.packageName, 1f, save = true)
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
        appScales.toMap().forEach { (app, scale) ->
          xml.append("<appScale package=\"$app\" factor=\"$scale\"/>\n")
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
        val importedScales = mutableMapOf<String, Float>()
        context.contentResolver.openInputStream(uri).use {
          val parser = XmlPullParserFactory.newInstance().newPullParser()
          parser.setInput(it, Xml.Encoding.UTF_8.toString())
          iconPackDB.transaction {
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
              if (parser.eventType != XmlPullParser.START_TAG) continue
              if (parser.name == "appScale") {
                val scale = parser["factor"]?.toFloatOrNull()?.takeIf { it in APP_SCALE_RANGE }
                parser["package"]?.let { app -> scale?.let { importedScales[app] = it } }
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
        if (importedScales.isNotEmpty()) {
          appScales.putAll(importedScales)
          saveAppScales()
        }
        withContext(Dispatchers.Main) {
          Toast.makeText(context, R.string.iconVariant_info_imported, Toast.LENGTH_LONG).show()
        }
      }
    }
}
