package com.richardluo.globalIconPack.xposed

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import androidx.core.content.edit
import com.richardluo.globalIconPack.iconPack.getSC
import com.richardluo.globalIconPack.iconPack.model.IconEntry
import com.richardluo.globalIconPack.iconPack.source.EmptySource
import com.richardluo.globalIconPack.reflect.ActivityThread
import com.richardluo.globalIconPack.utils.Logger.logD
import com.richardluo.globalIconPack.utils.Logger.logE
import com.richardluo.globalIconPack.utils.allConstructors
import com.richardluo.globalIconPack.utils.allMethods
import com.richardluo.globalIconPack.utils.classOf
import com.richardluo.globalIconPack.utils.deoptimize
import com.richardluo.globalIconPack.utils.field
import com.richardluo.globalIconPack.utils.getOrNull
import com.richardluo.globalIconPack.utils.hookCompat
import com.richardluo.globalIconPack.utils.isHighByte
import com.richardluo.globalIconPack.utils.runSafe
import com.richardluo.globalIconPack.utils.withHighByte
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface
import java.time.LocalDate
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Samsung only: the parts of One UI Home (home screen, app drawer, Recents, edge panels) that need
 * more than the framework hooks. The icons themselves come from [ReplaceIcon] and
 * [SamsungNoIconTray]; One UI Home then saves them in its Icon.db.
 *
 * @param liveIcons redraw calendar icons of the pack when the day changes
 */
class SamsungHome(private val liveIcons: Boolean) : Hook {
  private companion object {
    // One UI Home refreshes the icon of its own calendar by itself
    const val CALENDAR_PACKAGE = "com.samsung.android.calendar"
    const val PREFERENCES = "globalIconPack"
    const val KEY_CALENDAR_DAY = "calendarDay"
    const val STARTUP_DELAY = 10_000L
  }

  context(xposed: XposedInterface)
  override fun onHookOneUIHome(param: XposedModuleInterface.PackageReadyParam) {
    runSafe { hookAppAnimation(param) }
    if (liveIcons && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
      runSafe { CalendarRefresher().hook() }
  }

  /**
   * The open and close animation takes an adaptive icon apart: it stretches the background layer to
   * the size of the window and clips everything to the One UI shape. A pack icon has nothing useful
   * in the background layer and its own shape. For icon packs from the theme store One UI Home
   * scales the icon as it is instead, so ask for the same.
   */
  context(xposed: XposedInterface)
  private fun hookAppAnimation(param: XposedModuleInterface.PackageReadyParam) {
    fun usesIconPack() = getSC().let { it != null && it !is EmptySource }

    val setupData = classOf("com.honeyspace.transition.anim.floating.entity.SetupData", param)
    val useCurrentDrawableF = setupData?.field("useCurrentDrawable")
    val player = classOf("com.honeyspace.transition.anim.floating.PlayerImpl", param)
    if (setupData == null || useCurrentDrawableF == null || player == null) {
      logD("Unknown One UI Home animation, leave it alone")
      return
    }

    setupData.allConstructors().hookCompat {
      after { if (usesIconPack()) useCurrentDrawableF.setBoolean(thisObject, true) }
    }

    // Would fill the window with a colour picked from the icon
    player.allMethods($$"setupGetBackgroundDrawableTask$lambda$0").deoptimize()
    player.allMethods("isFakeAdaptiveAllowed").hookCompat {
      before { if (usesIconPack()) result = false }
    }
  }

  /**
   * One UI Home saves every icon until the app is updated, so a calendar icon of the pack would keep
   * the day it was loaded on. When the day changes, report the calendar apps as changed to the
   * launcher's own LauncherApps callbacks. That is what it gets after an app update, so it reloads
   * exactly these icons everywhere. Runs once a day, there is no timer.
   */
  private class CalendarRefresher {
    private val callbacks =
      Collections.synchronizedMap(WeakHashMap<LauncherApps.Callback, Handler>())
    private val started = AtomicBoolean()

    context(xposed: XposedInterface)
    fun hook() {
      // Calls the hooked overload
      LauncherApps::class
        .java
        .allMethods("registerCallback", LauncherApps.Callback::class.java)
        .deoptimize()
      LauncherApps::class
        .java
        .allMethods("registerCallback", LauncherApps.Callback::class.java, Handler::class.java)
        .hookCompat {
          after {
            val callback = args[0] as? LauncherApps.Callback ?: return@after
            callbacks[callback] = args[1] as? Handler ?: Handler(Looper.getMainLooper())
            if (started.compareAndSet(false, true)) {
              val context = ActivityThread.currentApplication()
              if (context == null) started.set(false) else runSafe { start(context) }
            }
          }
        }
      LauncherApps::class
        .java
        .allMethods("unregisterCallback", LauncherApps.Callback::class.java)
        .hookCompat { after { callbacks.remove(args[0]) } }
    }

    private fun start(context: Application) {
      context.registerReceiver(
        object : BroadcastReceiver() {
          override fun onReceive(context: Context, intent: Intent) = refreshIfNeeded(context)
        },
        IntentFilter().apply {
          addAction(Intent.ACTION_DATE_CHANGED)
          addAction(Intent.ACTION_TIME_CHANGED)
          addAction(Intent.ACTION_TIMEZONE_CHANGED)
        },
      )
      // The day may have changed while the launcher was not running
      Handler(Looper.getMainLooper()).postDelayed({ refreshIfNeeded(context) }, STARTUP_DELAY)
    }

    private fun refreshIfNeeded(context: Context) {
      thread(name = "GIP-Calendar") {
        runCatching {
          // The day has to survive restarts, just like the icons do
          val pref = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
          val today = LocalDate.now().toEpochDay()
          val lastDay = pref.getLong(KEY_CALENDAR_DAY, today)
          if (getSC() == null) return@runCatching
          if (lastDay != today) refresh(context)
          if (lastDay != today || !pref.contains(KEY_CALENDAR_DAY))
            pref.edit { putLong(KEY_CALENDAR_DAY, today) }
        }
          .getOrNull { logE(it) }
      }
    }

    private fun refresh(context: Context) {
      val apps = findCalendarApps(context.getSystemService(LauncherApps::class.java) ?: return)
      if (apps.isEmpty()) return
      logD("Refresh calendar icons: $apps")
      val targets = synchronized(callbacks) { callbacks.toMap() }
      targets.forEach { (callback, handler) ->
        handler.post {
          runSafe { apps.forEach { (packageName, user) -> callback.onPackageChanged(packageName, user) } }
        }
      }
    }

    private fun findCalendarApps(launcherApps: LauncherApps): Set<Pair<String, UserHandle>> {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return emptySet()
      val sc = getSC() ?: return emptySet()
      return launcherApps.profiles
        .flatMap { user ->
          // Throws for a locked or paused profile
          runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
        }
        .filter {
          val icon = it.activityInfo.icon
          icon.isHighByte(ReplaceIcon.IN_SC) &&
            it.activityInfo.packageName != CALENDAR_PACKAGE &&
            sc.getIconEntry(icon.withHighByte(ReplaceIcon.SC_DEFAULT))?.type ==
              IconEntry.Type.Calendar
        }
        .mapTo(mutableSetOf()) { it.activityInfo.packageName to it.user }
    }
  }
}
